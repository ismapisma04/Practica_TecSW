# Practica_TecSW — eBici

Sistema de préstamo de bicicletas eléctricas para ayuntamientos (TySWeb 2026/2027).

| Componente | Puerto | Qué es |
|---|---|---|
| `beusu` | 8080 | Cuentas, login, tokens, 2FA y pagos (Stripe) |
| `bealquileres` | 8081 | Municipios, estaciones, bicicletas, compras, alquileres, mapa (WebSocket `/ws/mapa`) |
| `simulador` | 8082 | Mueve las bicis y avisa a bealquileres al llegar (Dejar) |
| `feayto` | 4200 | Frontend de empleados de ayuntamiento |
| `feus` | 4201 | Frontend de ciudadanos |

BD: MySQL en `127.0.0.1:3306` (`Usuarios` para beusu; `tysweb2627alquileres` para bealquileres y simulador). Se crean solas.

## 1. Secretos

Las contraseñas y claves **no** están en `application.properties`. En cada backend copia
`secrets.properties.example` como `secrets.properties` (está en `.gitignore`) y rellénalo:

- `spring.datasource.password`: contraseña de MySQL.
- `internal.api-key`: **la misma** en los tres backends (beusu y el simulador la usan para llamar a bealquileres).
- Solo beusu: `spring.mail.*`, `stripe.secret-key`, `stripe.public-key` y `app.payments.simulado`.

Sin claves de Stripe pon `app.payments.simulado=true`: los pagos se dan por buenos sin tarjeta (solo para desarrollo).
Con claves de prueba (`sk_test_…` / `pk_test_…`) se usa Stripe de verdad; tarjeta de prueba `4242 4242 4242 4242`.

## 2. Arrancar

Orden: **bealquileres antes que el simulador** (bealquileres crea las tablas que el simulador lee).

```bash
cd beusu        && ./mvnw spring-boot:run
cd bealquileres && ./mvnw spring-boot:run
cd simulador    && ./mvnw spring-boot:run      # SIMULADOR_FACTOR_VELOCIDAD=20 para trayectos rápidos
cd feayto       && npx ng serve                # http://localhost:4200
cd feus         && npx ng serve                # http://localhost:4201
```

Para probar sin servidor de correo: `APP_EMAIL_ENABLED=false` en beusu; el token de confirmación se consulta en
`GET http://localhost:8080/dev/email-inbox?email=...`.

### Con poca memoria (≤ 8 GB)

Tres backends + dos `ng serve` + Maven pueden agotar la RAM. Alternativa ligera:

```bash
# Backends: java directo con memoria limitada (no deja un Maven residente por backend)
cd beusu && ./mvnw -q compile dependency:build-classpath -Dmdep.outputFile=cp.txt
java -Xmx384m -XX:+UseSerialGC -cp target/classes:$(cat cp.txt) edu.uclm.esi.tysweb.beusu.BeusuApplication
# (igual con bealquileres y simulador)

# Frontends: compilar una vez y servir la carpeta dist en lugar de ng serve
cd feayto && npx ng build && npx http-server dist/feayto/browser -p 4200 --proxy http://localhost:4200?
```

## 3. Pruebas E2E (feayto)

Con beusu, bealquileres y feayto arrancados y un empleado de prueba confirmado:

```bash
cd feayto
E2E_EMAIL=e2e.prueba@uclm.es E2E_PWD=Pruebas123 npm run e2e:cucumber   # HEADLESS=true sin ventana
```

## 4. Casos de uso

**Empleado (feayto):** registro, confirmar cuenta, login (con 2FA si está activado), recuperar contraseña,
Especificar municipio y Ubicar estación (*Ubicar estaciones*), Comprar bicicletas (preasignación de 30 min + pago
sin webhook, anexo 11.3), Ubicar bicicletas, Gestionar bicicleta (*Gestionar vehículos*) y Consultar mapa
(*Gestionar tráfico*, por WebSocket).

**Ciudadano (feus):** registro sin municipio, cuota única de 100 €, Alquilar (API Geolocation o coordenadas de
prueba, estación más cercana, bici por batería y estación de destino). Al llegar, el simulador hace **Dejar**
automáticamente y descuenta la batería según la distancia (100 % = 50 km). Las bicis aparcadas se recargan solas
(4 h de 0 a 100 %).
