/**
 * Preparación de datos de las pruebas usando SOLO la API pública de los backends
 * (sin tocar la base de datos a mano, sección 12.1). Todo es idempotente: si los datos
 * ya existen se reutilizan, así la prueba se puede ejecutar todas las veces que se quiera.
 *
 * Requisitos: beusu con APP_EMAIL_ENABLED=false (los tokens de confirmación se leen de
 * /dev/email-inbox) y app.payments.simulado=true; bealquileres arrancado con el perfil
 * "test" (--spring.profiles.active=test, para el endpoint de batería) y simulador arrancado.
 *
 * Doble factor: el ciudadano de pruebas activa el 2FA con la API y el test guarda el
 * secreto TOTP, así que calcula el código de 6 dígitos igual que Google Authenticator.
 * El 2FA no se desactiva para las pruebas.
 */
import { createHmac } from 'node:crypto';
import { BEALQUILERES_URL, BEUSU_URL, CENTRO_MUNICIPIO, EMPLEADO_EMAIL, MUNICIPIO, PWD, SIMULADOR_URL } from './config';

export interface Estacion {
  id: number; nombre: string; municipio: string; latitud: number; longitud: number;
  capacidad: number; aparcadas: number; enCamino: number; disponibles: number;
}
export interface Vehiculo {
  id: number; matricula: string; bateria: number; activo: boolean;
  estacionId: number | null; alquilada: boolean; preasignada: boolean;
}
export interface Alquiler {
  id: number; estado: 'EN_CURSO' | 'EXCEDIDO' | 'DEVUELTO'; matricula: string; vehiculoId: number;
  origen: string; destino: string;
}

const PREFIJO_ORIGEN = 'E2E ORIGEN';
const PREFIJO_DESTINO = 'E2E DESTINO';

// ------------------------------------------------------------------ HTTP

async function http<T>(method: string, url: string, opts: { body?: unknown; token?: string } = {}): Promise<T> {
  const headers: Record<string, string> = {};
  if (opts.body !== undefined) headers['Content-Type'] = 'application/json';
  if (opts.token) headers['Authorization'] = `Bearer ${opts.token}`;
  let res: Response;
  try {
    res = await fetch(url, {
      method, headers, redirect: 'manual',
      body: opts.body === undefined ? undefined : (typeof opts.body === 'string' ? opts.body : JSON.stringify(opts.body))
    });
  } catch {
    throw new Error(`No se puede conectar con ${new URL(url).origin}. ¿Están arrancados los backends?`);
  }
  const texto = await res.text();
  if (res.status >= 400) throw new HttpError(res.status, `${method} ${url} -> ${res.status}: ${texto}`);
  return (texto && res.headers.get('content-type')?.includes('json') ? JSON.parse(texto) : texto) as T;
}

export class HttpError extends Error {
  constructor(readonly status: number, message: string) { super(message); }
}

// ------------------------------------------------------------------ Cuentas

/** PNG mínimo para la firma obligatoria del registro de ciudadano */
function firmaPng(): string {
  return 'data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC';
}

// ------------------------------------------------------------------ TOTP (RFC 6238)

function base32(secreto: string): Buffer {
  const alfabeto = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const c of secreto.replace(/=+$/, '').toUpperCase()) {
    const v = alfabeto.indexOf(c);
    if (v >= 0) bits += v.toString(2).padStart(5, '0');
  }
  const bytes: number[] = [];
  for (let i = 0; i + 8 <= bits.length; i += 8) bytes.push(parseInt(bits.slice(i, i + 8), 2));
  return Buffer.from(bytes);
}

/** Código de 6 dígitos que mostraría Google Authenticator para ese secreto ahora mismo */
export function totp(secreto: string, instante = Date.now()): string {
  const contador = Buffer.alloc(8);
  contador.writeBigUInt64BE(BigInt(Math.floor(instante / 1000 / 30)));
  const h = createHmac('sha1', base32(secreto)).update(contador).digest();
  const o = h[h.length - 1] & 0xf;
  const n = ((h[o] & 0x7f) << 24) | (h[o + 1] << 16) | (h[o + 2] << 8) | h[o + 3];
  return (n % 1_000_000).toString().padStart(6, '0');
}

async function login(email: string, secreto2FA?: string): Promise<string | null> {
  try {
    let r = await http<{ sessionToken: string; requires2FA: boolean }>('POST', `${BEUSU_URL}/users/login`,
      { body: { email, password: PWD } });
    if (r.requires2FA) {
      if (!secreto2FA) throw new Error(`La cuenta ${email} tiene 2FA y el test no conoce su secreto`);
      r = await http('POST', `${BEUSU_URL}/users/login`,
        { body: { email, password: PWD, code: Number(totp(secreto2FA)) } });
    }
    return r.sessionToken;
  } catch (e) {
    if (e instanceof HttpError && [401, 403, 404].includes(e.status)) return null;
    throw e;
  }
}

async function confirmar(email: string): Promise<void> {
  let inbox: string;
  try {
    inbox = await http<string>('GET', `${BEUSU_URL}/dev/email-inbox?email=${encodeURIComponent(email)}`);
  } catch {
    throw new Error('No se puede leer /dev/email-inbox: arranca beusu con APP_EMAIL_ENABLED=false');
  }
  const tokens = (typeof inbox === 'string' ? inbox : JSON.stringify(inbox)).match(/[0-9a-f]{32}/g);
  if (!tokens) throw new Error(`No hay correo de confirmación para ${email}`);
  await http('GET', `${BEUSU_URL}/users/confirm?token=${tokens[tokens.length - 1]}`);
}

async function pagar(token: string, concepto: 'CUOTA' | 'COMPRA_BICIS', compraId?: string): Promise<void> {
  const pre = await http<{ pagoId: string; simulado: boolean }>('POST', `${BEUSU_URL}/payments/prepay`,
    { body: { concepto, compraId: compraId ?? null }, token });
  if (!pre.simulado) throw new Error('Los pagos no están simulados: pon app.payments.simulado=true en beusu');
  await http('POST', `${BEUSU_URL}/payments/confirm`, { body: { pagoId: pre.pagoId }, token });
}

async function tokenEmpleado(): Promise<string> {
  const token = await login(EMPLEADO_EMAIL);
  if (token) return token;
  // Solo la primera vez. beusu valida el municipio con idee.es, que a veces tarda más de su
  // timeout y responde 504 (controlado, RC-DISP-01): se reintenta un par de veces.
  for (let intento = 1; ; intento++) {
    try {
      await http('PUT', `${BEUSU_URL}/users/registerMunicipio`, {
        body: {
          nombre: 'E2E', apellidos: 'Empleado de pruebas', email: EMPLEADO_EMAIL, pwd1: PWD, pwd2: PWD,
          municipio: MUNICIPIO, latitud: CENTRO_MUNICIPIO.lat, longitud: CENTRO_MUNICIPIO.lon
        }
      });
      break;
    } catch (e) {
      if (!(e instanceof HttpError && [503, 504].includes(e.status)) || intento === 3) throw e;
    }
  }
  await confirmar(EMPLEADO_EMAIL);
  const nuevo = await login(EMPLEADO_EMAIL);
  if (!nuevo) throw new Error('El empleado de pruebas no puede iniciar sesión');
  return nuevo;
}

/**
 * Ciudadano NUEVO en cada ejecución (registrado, confirmado y con la cuota pagada): así
 * ninguna ejecución depende de lo que dejó la anterior (p. ej. una bici aún en ruta).
 */
export async function crearCiudadanoConCuota(): Promise<{ email: string; pwd: string; token: string }> {
  const email = `e2e.ciudadano.${Date.now()}.${Math.floor(Math.random() * 1000)}@uclm.es`;
  await http('PUT', `${BEUSU_URL}/users/registerCiudadano`, {
    body: { nombre: 'Lucía', apellidos: 'Prueba E2E', email, pwd1: PWD, pwd2: PWD, firma: firmaPng() }
  });
  await confirmar(email);
  const token = await login(email);
  if (!token) throw new Error(`El ciudadano ${email} no puede iniciar sesión`);
  await pagar(token, 'CUOTA');
  return { email, pwd: PWD, token };
}

/**
 * Activa el doble factor del ciudadano como lo haría desde feus (activate2FA + verify2FACode)
 * y devuelve el secreto TOTP, que el test usa para calcular el código en cada login.
 */
export async function activar2FA(email: string, token: string): Promise<string> {
  const url = await http<string>('POST', `${BEUSU_URL}/users/activate2FA`, { token });
  const secreto = decodeURIComponent(String(url)).match(/secret=([A-Z2-7]+)/i)?.[1];
  if (!secreto) throw new Error(`beusu no ha devuelto el secreto TOTP: ${url}`);
  await http('POST', `${BEUSU_URL}/users/verify2FACode`, { body: { email, code: Number(totp(secreto)) }, token });
  return secreto;
}

/** Comprueba que, con el 2FA activado, el login sin código no da token y con código sí */
export async function loginCon2FA(email: string, secreto: string): Promise<{ sinCodigo: boolean; conCodigo: string | null }> {
  const r = await http<{ sessionToken: string | null; requires2FA: boolean }>('POST', `${BEUSU_URL}/users/login`,
    { body: { email, password: PWD } });
  return { sinCodigo: r.requires2FA && !r.sessionToken, conCodigo: await login(email, secreto) };
}

// ------------------------------------------------------------------ Estaciones y bicis

const estaciones = (tok: string) => http<Estacion[]>('GET', `${BEALQUILERES_URL}/api/estaciones`, { token: tok });
const vehiculos = (tok: string) => http<Vehiculo[]>('GET', `${BEALQUILERES_URL}/api/vehiculos/mios`, { token: tok });
const libres = (e: Estacion) => e.capacidad - e.aparcadas - e.enCamino;
const sinUbicar = (v: Vehiculo) => v.estacionId === null && v.activo && !v.alquilada && !v.preasignada;

async function estacionE2E(tok: string, prefijo: string, capacidad: number): Promise<Estacion> {
  const existente = (await estaciones(tok)).find(e => e.nombre.startsWith(prefijo));
  if (existente) return existente;
  const puntos = await http<{ id: string; nombre: string; ocupado: boolean }[]>('GET',
    `${BEALQUILERES_URL}/api/estaciones/puntos?limite=200`, { token: tok });
  const libre = puntos.find(p => !p.ocupado);
  if (!libre) throw new Error('No quedan puntos de interés libres para crear la estación de pruebas');
  return http<Estacion>('POST', `${BEALQUILERES_URL}/api/estaciones`,
    { body: { featureId: libre.id, capacidad, nombre: `${prefijo} ${libre.nombre}` }, token: tok });
}

/** Ubica n bicis en la estación; si no hay bicis del municipio sin ubicar, las compra (pago simulado). */
async function ubicar(tok: string, estacionId: number, n: number): Promise<number[]> {
  let ids = (await vehiculos(tok)).filter(sinUbicar).map(v => v.id);
  if (ids.length < n) {
    const faltan = n - ids.length;
    for (let creadas = 0; creadas < faltan; creadas += 5) // createVehicles admite hasta 5
      await http('POST', `${BEALQUILERES_URL}/api/vehiculos/createVehicles`,
        { body: String(Math.min(5, faltan - creadas)), token: tok });
    const compra = await http<{ id: string }>('POST', `${BEALQUILERES_URL}/api/vehiculos/prerreservar`,
      { body: { cantidad: faltan }, token: tok });
    await pagar(tok, 'COMPRA_BICIS', compra.id);
    ids = (await vehiculos(tok)).filter(sinUbicar).map(v => v.id);
  }
  const lote = ids.slice(0, n);
  await http('POST', `${BEALQUILERES_URL}/api/estaciones/${estacionId}/vehiculos`, { body: { vehiculoIds: lote }, token: tok });
  return lote;
}

/**
 * Estación de origen con al menos 2 bicis activas disponibles y exactamente una bici
 * marcada como no activa (para comprobar RN-BIC-04). Devuelve la estación y la matrícula
 * de la bici no activa.
 */
export async function prepararEstacionOrigen(): Promise<{ origen: Estacion; matriculaNoActiva: string }> {
  const tok = await tokenEmpleado();
  const muni = await http<{ cargado: boolean }>('GET', `${BEALQUILERES_URL}/api/municipios/mio`, { token: tok });
  if (!muni.cargado) await http('POST', `${BEALQUILERES_URL}/api/municipios/load`, { token: tok });

  const origen = await estacionE2E(tok, PREFIJO_ORIGEN, 10);
  const enOrigen = () => vehiculos(tok).then(vs => vs.filter(v => v.estacionId === origen.id));

  let noActiva = (await enOrigen()).find(v => !v.activo);
  if (!noActiva) {
    const [id] = await ubicar(tok, origen.id, 1);
    await http('PUT', `${BEALQUILERES_URL}/api/vehiculos/${id}/estado`,
      { body: { activo: false, observacion: 'E2E: pinchada, no debe ofrecerse' }, token: tok });
    noActiva = (await enOrigen()).find(v => v.id === id)!;
  }

  // 3: una puede usarse para el escenario de batería baja y siguen quedando 2 alquilables
  const disponibles = (await enOrigen()).filter(v => v.activo && !v.alquilada && !v.preasignada).length;
  if (disponibles < 3) await ubicar(tok, origen.id, 3 - disponibles);

  const actualizada = (await estaciones(tok)).find(e => e.id === origen.id)!;
  return { origen: actualizada, matriculaNoActiva: noActiva.matricula };
}

/** Garantiza otra estación del municipio con hueco libre para usar como destino. */
export async function prepararDestinoConHueco(origenId: number): Promise<void> {
  const tok = await tokenEmpleado();
  const conHueco = (await estaciones(tok)).some(e => e.id !== origenId && libres(e) > 0);
  if (!conHueco) {
    const destino = (await estaciones(tok)).find(e => e.nombre.startsWith(PREFIJO_DESTINO));
    if (destino) throw new Error(`Todas las estaciones de ${MUNICIPIO} están llenas`);
    await estacionE2E(tok, PREFIJO_DESTINO, 50);
  }
}

// ------------------------------------------------------------------ Consultas para los oráculos

export const alquilerActual = (token: string) =>
  http<Alquiler | string>('GET', `${BEALQUILERES_URL}/api/ciudadano/alquileres/actual`, { token })
    .then(a => (typeof a === 'string' ? null : a));

export const bicisDisponibles = (token: string, estacionId: number) =>
  http<Vehiculo[]>('GET', `${BEALQUILERES_URL}/api/ciudadano/estaciones/${estacionId}/vehiculos`, { token });

export const destinosDesde = (token: string, estacionId: number) =>
  http<Estacion[]>('GET', `${BEALQUILERES_URL}/api/ciudadano/estaciones/${estacionId}/destinos`, { token });

/** Intenta alquilar por la API (sin pasar por la UI) y devuelve el código HTTP */
export async function intentarAlquilar(token: string, vehiculoId: number, destinoId: number): Promise<number> {
  try {
    await http('POST', `${BEALQUILERES_URL}/api/ciudadano/alquileres`, { body: { vehiculoId, destinoId }, token });
    return 200;
  } catch (e) {
    if (e instanceof HttpError) return e.status;
    throw e;
  }
}

/** Fija la batería de una bici con el endpoint de pruebas (solo existe con el perfil "test") */
export async function fijarBateria(vehiculoId: number, bateria: number): Promise<void> {
  try {
    await http('PUT', `${BEALQUILERES_URL}/api/test/vehiculos/${vehiculoId}/bateria`, { body: { bateria } });
  } catch (e) {
    if (e instanceof HttpError && e.status === 404)
      throw new Error('Arranca bealquileres con --spring.profiles.active=test para poder fijar la batería');
    throw e;
  }
}

export const bicisEnSimulador = (municipio: string) =>
  http<{ matricula: string; alquilerId: number | null }[]>('GET',
    `${SIMULADOR_URL}/simulador/getVehiculos/${encodeURIComponent(municipio)}`);
