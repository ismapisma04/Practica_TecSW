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

### Prueba funcional del caso de uso Alquilar (feus, sección 12.1)

Escenario normal de *Alquilar una bicicleta por parte de un usuario existente* ([features/alquilar.feature](feus/features/alquilar.feature)).
Necesita beusu (con `APP_EMAIL_ENABLED=false` y `app.payments.simulado=true`), bealquileres, simulador y feus arrancados:

```bash
cd feus
HEADLESS=true npm run e2e:cucumber     # sin HEADLESS se ve el navegador; informe en features/informe-cucumber.html
```

Es reproducible y reejecutable sin tocar la BD: los *Antecedentes* preparan todo con la API pública (estación
`E2E ORIGEN` con bicis activas y una bici **no activa**, otra estación con hueco y un ciudadano **nuevo** confirmado
y con la cuota pagada). Playwright da al navegador la posición de la estación y se pulsa *Usar mi ubicación*
(API Geolocation real, RT-LOC-03). Oráculos: la estación más cercana es la de origen; las bicis mostradas coinciden
con las disponibles en bealquileres y enseñan su batería; la bici no activa no aparece (RN-BIC-04); feus confirma
el alquiler; bealquileres tiene el alquiler de esa bici a nombre del ciudadano con ese origen y destino; la bici ya no
se ofrece en el origen; y el simulador la está moviendo (o ya la ha devuelto).

## 4. Pruebas de rendimiento (JMeter)

Alquiler de múltiples bicicletas al azar simultáneamente (sección 12.2). Necesita los tres backends arrancados,
beusu con `APP_EMAIL_ENABLED=false` y `app.payments.simulado=true`, y conviene el simulador con
`SIMULADOR_FACTOR_VELOCIDAD=60` para que las bicis vuelvan pronto y se pueda repetir la prueba.

```bash
./perf/ejecutar.sh 20        # 20 ciudadanos; informe HTML en perf/resultados/<fecha>/informe/index.html
```

1. `perf/preparar_datos.py` deja la BD en un estado conocido usando solo la API (empleado de prueba, estaciones con
   hueco, bicis compradas y ubicadas, N ciudadanos con la cuota pagada, ningún trayecto en curso) y escribe
   `perf/ciudadanos.csv`. Es idempotente: no hace falta tocar la BD a mano.
2. `perf/alquiler-concurrente.jmx`: cada hilo es un ciudadano: login → estaciones cercanas → estación **al azar** con
   bicis → bici **al azar** → destino **al azar** → un *Synchronizing Timer* los suelta a todos a la vez → alquilar.
   Oráculos: solo 201 o 409 (nunca 5xx), ninguna bici alquilada dos veces (RC-CON-01), operaciones sin servicios
   externos en menos de 2 s (RC-PER-01).

JMeter 5.6.3 necesita Java ≤ 21 para sus scripts Groovy: `ejecutar.sh` usa `/usr/lib/jvm/java-21-openjdk-amd64` si
existe (o `JMETER_JAVA_HOME`). Para abrir el plan en la GUI:
`JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ~/apache-jmeter-5.6.3/bin/jmeter -t perf/alquiler-concurrente.jmx`.

## 5. Casos de uso

**Empleado (feayto):** registro, confirmar cuenta, login (con 2FA si está activado), recuperar contraseña,
Especificar municipio y Ubicar estación (*Ubicar estaciones*), Comprar bicicletas (preasignación de 30 min + pago
sin webhook, anexo 11.3), Ubicar bicicletas, Gestionar bicicleta (*Gestionar vehículos*) y Consultar mapa
(*Gestionar tráfico*, por WebSocket).

**Ciudadano (feus):** registro sin municipio, cuota única de 100 €, Alquilar (API Geolocation o coordenadas de
prueba, estación más cercana, bici por batería y estación de destino). Al llegar, el simulador hace **Dejar**
automáticamente y descuenta la batería según la distancia (100 % = 50 km). Las bicis aparcadas se recargan solas
(4 h de 0 a 100 %).

**Puntos extra (feus, sección 14.1):** en el paso 2 de Alquilar hay un mapa (OpenStreetMap + Leaflet) con la
posición del ciudadano (Geolocation o coordenadas de prueba) y **las estaciones de su municipio**, que es el de la
estación más cercana (`GET /api/ciudadano/municipio/estaciones?lat&lon`). Al elegir una estación se dibuja la
**ruta caminando** hasta ella, con distancia y minutos (`GET /api/ciudadano/estaciones/{id}/ruta-a-pie?lat&lon`).
La ruta la calcula bealquileres con OSRM y el perfil `foot` (`rutas.url` y timeouts en `application.properties`;
504 si no responde, 503 si falla). No se usa CartoCiudad porque su API de rutas ignora `vehicle=WALK` y devuelve
la ruta en coche. Si el servicio de rutas cae, el mapa y el alquiler siguen funcionando.

**Confirmar cuenta con un enlace que no vale:** beusu responde con el código adecuado (404 no existe, 409 ya
confirmada, 410 caducado) pero, como el enlace se abre en el navegador, devuelve una página que lo explica y lleva
al registro (o al login, si ya estaba confirmada) del frontend que corresponda (`&f=c` en los enlaces de ciudadano).
