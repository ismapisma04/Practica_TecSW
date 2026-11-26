#!/usr/bin/env python3
"""
Prepara los datos de la prueba de rendimiento "alquiler de múltiples bicicletas al
azar simultáneamente" (sección 12.2). Se puede ejecutar todas las veces que se quiera
(es idempotente) y usa SOLO la API pública de los backends, sin tocar la BD a mano:

  1. Empleado de prueba del municipio (registro + confirmación + login).
  2. Municipio cargado y estaciones con capacidad suficiente.
  3. Al menos BICIS bicicletas activas y aparcadas en estaciones (si faltan, se
     crean, se compran con pago simulado y se ubican, como haría feayto).
  4. N ciudadanos confirmados y con la cuota de 100 euros pagada (RN-ALQ-02).
  5. Espera a que ningún ciudadano de prueba tenga un alquiler en curso, para que
     cada ejecución empiece en el mismo estado.
  6. Escribe ciudadanos.csv (email,password) para el CSV Data Set de JMeter.

Requisitos: beusu con APP_EMAIL_ENABLED=false (los tokens se leen de /dev/email-inbox)
y app.payments.simulado=true; bealquileres y simulador arrancados.

Uso:  python3 perf/preparar_datos.py [--ciudadanos 20] [--bicis 20]
"""
import argparse
import base64
import json
import os
import re
import struct
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zlib

BEUSU = os.environ.get("BEUSU_URL", "http://localhost:8080")
BEALQ = os.environ.get("BEALQUILERES_URL", "http://localhost:8081")

MUNICIPIO = "Almagro"
CENTRO = (38.8887, -3.7119)
PWD = "Perf12345"
EMPLEADO = "perf.empleado@uclm.es"
PREFIJO_CIUDADANO = "perf.ciudadano"
CAPACIDAD_ESTACION_PERF = 20
CSV = os.path.join(os.path.dirname(os.path.abspath(__file__)), "ciudadanos.csv")


class HttpError(Exception):
    def __init__(self, status, body):
        super().__init__(f"HTTP {status}: {body}")
        self.status = status
        self.body = body


def http(method, url, body=None, token=None, raw=False):
    data = None
    headers = {}
    if body is not None:
        data = (body if isinstance(body, str) else json.dumps(body)).encode()
        headers["Content-Type"] = "application/json"
    if token:
        headers["sessionToken"] = token
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    # No seguir redirecciones (el enlace de confirmación redirige al frontend)
    opener = urllib.request.build_opener(NoRedirect)
    try:
        with opener.open(req, timeout=60) as r:
            txt = r.read().decode()
    except urllib.error.HTTPError as e:
        if e.code in (301, 302, 303):
            return None
        raise HttpError(e.code, e.read().decode(errors="replace")) from None
    if raw or not txt:
        return txt
    return json.loads(txt)


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


def paso(msg):
    print(f"• {msg}", flush=True)


# ------------------------------------------------------------------ cuentas

def firma_png():
    """PNG pequeño (una línea) para cumplir con la firma obligatoria del registro."""
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    w, h = 60, 20
    raw = b"".join(b"\x00" + bytes(0 if x == 3 * y else 255 for x in range(w) for _ in range(3)) for y in range(h))
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))
    return "data:image/png;base64," + base64.b64encode(png).decode()


def login(email):
    try:
        r = http("POST", f"{BEUSU}/users/login", {"email": email, "password": PWD})
    except HttpError as e:
        if e.status in (401, 403, 404):
            return None
        raise
    if r.get("requires2FA"):
        sys.exit(f"La cuenta {email} tiene 2FA activado: desactívalo para la prueba de rendimiento")
    return r["sessionToken"]


def confirmar(email):
    try:
        inbox = http("GET", f"{BEUSU}/dev/email-inbox?" + urllib.parse.urlencode({"email": email}), raw=True)
    except HttpError as e:
        sys.exit(f"No se puede leer /dev/email-inbox ({e}). Arranca beusu con APP_EMAIL_ENABLED=false")
    tokens = re.findall(r"[0-9a-f]{32}", inbox)
    if not tokens:
        sys.exit(f"No hay token de confirmación para {email} en /dev/email-inbox")
    http("GET", f"{BEUSU}/users/confirm?token={tokens[-1]}")


def cuenta(email, empleado):
    """Devuelve un token de sesión; registra y confirma la cuenta si hace falta."""
    token = login(email)
    if token:
        return token
    datos = {"nombre": "Perf", "apellidos": "Prueba Rendimiento", "email": email, "pwd1": PWD, "pwd2": PWD}
    if empleado:
        datos.update(municipio=MUNICIPIO, latitud=CENTRO[0], longitud=CENTRO[1])
        http("PUT", f"{BEUSU}/users/registerMunicipio", datos)
    else:
        datos["firma"] = firma_png()
        http("PUT", f"{BEUSU}/users/registerCiudadano", datos)
    confirmar(email)
    token = login(email)
    if not token:
        sys.exit(f"No se ha podido iniciar sesión con {email}")
    return token


def pagar(token, concepto, compra_id=None):
    pre = http("POST", f"{BEUSU}/payments/prepay", {"concepto": concepto, "compraId": compra_id}, token)
    if not pre.get("simulado"):
        sys.exit("Los pagos no están simulados: pon app.payments.simulado=true en beusu para preparar los datos")
    http("POST", f"{BEUSU}/payments/confirm", {"pagoId": pre["pagoId"]}, token)


# ------------------------------------------------------------------ estaciones y bicis

def estaciones(tok):
    return http("GET", f"{BEALQ}/api/estaciones", token=tok)


def libres(e):
    return e["capacidad"] - e["aparcadas"] - e["enCamino"]


def asegurar_capacidad(tok, necesaria):
    """Capacidad total >= necesaria, creando estaciones PERF en puntos de interés libres."""
    ests = estaciones(tok)
    total = sum(e["capacidad"] for e in ests)
    puntos = None
    while total < necesaria:
        if puntos is None:
            puntos = [p for p in http("GET", f"{BEALQ}/api/estaciones/puntos?limite=200", token=tok) if not p["ocupado"]]
        if not puntos:
            sys.exit("No quedan puntos de interés libres para crear estaciones")
        p = puntos.pop(0)
        e = http("POST", f"{BEALQ}/api/estaciones",
                 {"featureId": p["id"], "capacidad": CAPACIDAD_ESTACION_PERF, "nombre": f"PERF {p['nombre']}"}, tok)
        paso(f"Estación creada: {e['nombre']} (capacidad {e['capacidad']})")
        total += e["capacidad"]


def mias(tok):
    return http("GET", f"{BEALQ}/api/vehiculos/mios", token=tok)


def disponible(v):
    return v["estacionId"] is not None and v["activo"] and not v["alquilada"] and not v["preasignada"]


def sin_ubicar(v):
    return v["estacionId"] is None and v["activo"] and not v["alquilada"] and not v["preasignada"]


def comprar(tok, cantidad):
    """Caso de uso Comprar bicicletas: crear stock, prerreservar y pagar (simulado)."""
    falta = cantidad
    while falta > 0:  # createVehicles admite como máximo 5 por petición
        n = min(5, falta)
        http("POST", f"{BEALQ}/api/vehiculos/createVehicles", str(n), tok)
        falta -= n
    compra = http("POST", f"{BEALQ}/api/vehiculos/prerreservar", {"cantidad": cantidad}, tok)
    pagar(tok, "COMPRA_BICIS", compra["id"])
    paso(f"Compradas {cantidad} bicicletas (compra {compra['id']})")


def ubicar(tok, ids):
    """Reparte las bicis entre las estaciones (siempre a la que más huecos le quedan),
    para que la estación de origen elegida al azar en JMeter varíe de verdad."""
    ests = {e["id"]: e for e in estaciones(tok)}
    huecos = {i: libres(e) for i, e in ests.items()}
    lotes = {}
    for vid in ids:
        destino = max(huecos, key=huecos.get)
        if huecos[destino] <= 0:
            sys.exit(f"No hay hueco para {len(ids) - sum(map(len, lotes.values()))} bicis")
        huecos[destino] -= 1
        lotes.setdefault(destino, []).append(vid)
    for eid, lote in lotes.items():
        http("POST", f"{BEALQ}/api/estaciones/{eid}/vehiculos", {"vehiculoIds": lote}, tok)
        paso(f"Ubicadas {len(lote)} bicis en {ests[eid]['nombre']}")


# ------------------------------------------------------------------ main

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ciudadanos", type=int, default=20)
    ap.add_argument("--bicis", type=int, default=20)
    ap.add_argument("--espera", type=int, default=600, help="segundos máximos esperando a que acaben los trayectos")
    a = ap.parse_args()

    paso(f"Empleado {EMPLEADO} ({MUNICIPIO})")
    emp = cuenta(EMPLEADO, empleado=True)
    info = http("GET", f"{BEALQ}/api/municipios/mio", token=emp)
    if not info["cargado"]:
        paso("Cargando puntos de interés del municipio (idee.es)...")
        http("POST", f"{BEALQ}/api/municipios/load", token=emp)

    # Capacidad: las bicis aparcadas + un hueco de destino por ciudadano (cada alquiler ocupa uno)
    asegurar_capacidad(emp, a.bicis + a.ciudadanos)

    vs = mias(emp)
    disp = sum(1 for v in vs if disponible(v))
    paso(f"Bicis disponibles en estaciones: {disp}")
    if disp < a.bicis:
        libres_ids = [v["id"] for v in vs if sin_ubicar(v)]
        if len(libres_ids) < a.bicis - disp:
            comprar(emp, a.bicis - disp - len(libres_ids))
            libres_ids = [v["id"] for v in mias(emp) if sin_ubicar(v)]
        ubicar(emp, libres_ids[: a.bicis - disp])

    paso(f"{a.ciudadanos} ciudadanos con la cuota pagada")
    filas = []
    tokens = []
    for i in range(1, a.ciudadanos + 1):
        email = f"{PREFIJO_CIUDADANO}{i:03d}@uclm.es"
        tok = cuenta(email, empleado=False)
        if not http("GET", f"{BEUSU}/users/validateSession", token=tok)["cuotaPagada"]:
            pagar(tok, "CUOTA")
        filas.append(f"{email},{PWD}")
        tokens.append(tok)

    # Estado inicial reproducible: nadie con un trayecto en curso
    limite = time.time() + a.espera
    while True:
        en_curso = 0
        for tok in tokens:
            r = http("GET", f"{BEALQ}/api/ciudadano/alquileres/actual", token=tok)
            if r and r.get("estado") == "EN_CURSO":
                en_curso += 1
        if en_curso == 0:
            break
        if time.time() > limite:
            sys.exit(f"Siguen {en_curso} trayectos en curso. Arranca el simulador con SIMULADOR_FACTOR_VELOCIDAD alto")
        paso(f"Esperando a que terminen {en_curso} trayectos del simulador...")
        time.sleep(10)

    with open(CSV, "w") as f:
        f.write("\n".join(filas) + "\n")
    disp = sum(1 for v in mias(emp) if disponible(v))
    paso(f"Listo: {len(filas)} ciudadanos en {os.path.relpath(CSV)} y {disp} bicis disponibles")


if __name__ == "__main__":
    try:
        main()
    except HttpError as e:
        sys.exit(f"Error inesperado: {e}")
    except urllib.error.URLError as e:
        sys.exit(f"No se puede conectar con los backends ({e.reason}). ¿Están arrancados?")
