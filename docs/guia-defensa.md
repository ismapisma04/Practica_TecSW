# Guía para la defensa

## 1. "¿Cuál es el flujo desde que se compra una bici hasta que un ciudadano puede alquilarla?"

Es la pregunta de ejemplo del enunciado (sección 14). Respuesta por fases, con objetos y mensajes.

### Fase 0: identidad (en todas las fases)
- feayto y feus guardan el **token de sesión** que devolvió `POST /users/login` de beusu, y lo mandan en la cabecera
  `sessionToken` (lo añade `auth.interceptor.ts`).
- En bealquileres, **`AuthInterceptor`** lo valida en cada petición protegida llamando a beusu
  (`BeusuClient.validateSession` → `GET /users/validateSession`). beusu devuelve email, tipo, **municipio** y si ha
  pagado la cuota (`UsuarioSesionDto`). Por eso bealquileres nunca se fía del municipio que manda el front
  (sección 9.1).

### Fase 1: comprar (empleado, feayto → bealquileres → beusu → Stripe)
1. `ComprarBicisComponent.ngOnInit` → `GET /api/vehiculos/precio` → `VehiculoController.precio` →
   `CompraService.precio`: 1200 €, 30 min y cuántas bicis libres hay *(mensajes 1.1–1.2 del anexo)*.
2. "Ir al pago" → `POST /api/vehiculos/prerreservar` → `CompraService.prerreservar`:
   - libera las preasignaciones caducadas;
   - lee N bicis **sin municipio** con `SELECT … FOR UPDATE` (RN-COM-01, RC-CON-03);
   - crea una `Compra` en estado PREASIGNADA que caduca en 30 min;
   - a cada `Vehiculo` le pone `municipio`, `compraId` y `preasignadoHasta` *(2.1)*.
3. `POST /payments/prepay {concepto: COMPRA_BICIS, compraId}` → `PaymentsService.prepay` (beusu):
   - pide la compra a bealquileres por la API interna, para que el importe lo decida el servidor;
   - comprueba que la compra es del municipio del empleado;
   - crea el PaymentIntent en Stripe (`StripeGateway.crear`) y guarda un `Pago` PENDIENTE;
   - devuelve al front el `clientSecret` *(2.3)*.
4. El front muestra la tarjeta (Stripe Elements) y cobra **directamente contra Stripe**
   (`stripe.confirmCardPayment`) *(3, 4.1, 4.2)*.
5. `POST /payments/confirm {pagoId}` → `PaymentsService.confirm` *(4.3)*:
   - **le pregunta a Stripe** si está cobrado y por el importe correcto (antifraude);
   - llama a `POST /api/internal/compras/{id}/confirmar` en bealquileres → `CompraService.confirmar`: quita
     `preasignadoHasta`, así que **la bici queda asignada definitivamente al municipio** (RN-COM-03), y la compra
     pasa a CONFIRMADA *(4.3.1.2)*.
   - Si la preasignación había caducado, recibe 409 y hace el reembolso.
   - Si nadie paga, `MantenimientoService.caducarPreasignaciones` (cada minuto) devuelve las bicis a "sin asignar".

### Fase 2: preparar el municipio y ubicar (empleado)
6. **Especificar municipio** (`MunicipioService.load`) carga los puntos de interés de idee.es (RN-MUN-01).
   **Ubicar estación** (`EstacionService.crear`) crea una `Estacion` sobre uno de esos puntos, con su capacidad.
   Estos dos pasos pueden hacerse antes de comprar.
7. **Ubicar bicis** → `EstacionService.ubicar`:
   - bloquea la estación (`FOR UPDATE`);
   - comprueba que las bicis son del municipio y ya están pagadas;
   - comprueba que caben, contando también las bicis que van de camino (RN-EST-03, RC-CON-02);
   - les pone la estación y sus coordenadas.

   Desde ese momento la bici está **en estación** y, si está activa, es alquilable (RN-ALQ-01).

### Fase 3: alquilar (ciudadano, feus → bealquileres → simulador)
8. `AlquilarComponent.localizar()` obtiene la posición con la **API Geolocation** (o las coordenadas de prueba,
   RT-LOC-04). Con ella pide `GET /api/ciudadano/estaciones?lat&lon` → `AlquilerService.cercanas`. El mapa muestra
   las estaciones del municipio y la ruta a pie (puntos extra).
9. `GET /estaciones/{id}/vehiculos` → `VehiculoDao.findDisponibles`: bicis activas, no alquiladas y no
   preasignadas, ordenadas por batería (RN-BIC-04).
10. `POST /api/ciudadano/alquileres {vehiculoId, destinoId}` → `AlquilerService.alquilar`, todo en una transacción:
    - comprueba que ha pagado la cuota (402) y que no tiene ningún alquiler abierto (409) (RN-ALQ-02);
    - bloquea origen y destino por orden de id y comprueba que el destino tiene hueco;
    - `retirarParaAlquiler`: el UPDATE condicional que solo gana uno (RC-CON-01);
    - crea el `Alquiler` EN_CURSO;
    - `SimuladorClient.iniciarRuta` → `POST /simulador/alquileres` en el simulador. Si falla, **rollback**.
11. El simulador (`SimuladorService.iniciarAlquiler`):
    - pide la ruta a CartoCiudad y lanza un `VehiculoThread` que mueve la bici;
    - descuenta la batería según la distancia (100 % = 50 km, RN-BIC-01/02).

    feayto ve la bici moverse por el **WebSocket** `/ws/mapa` (`MapaWebSocketHandler` envía una foto cada 2 s).

### Fase 4: dejar (simulador → bealquileres)
12. Al llegar, `BealquileresNotifier.dejar` → `POST /api/internal/alquileres/{id}/dejar`, con clave interna y
    reintentos → `AlquilerService.dejar`:
    - la bici pasa a la estación de destino, con su batería y los km sumados;
    - el alquiler queda DEVUELTO y el ciudadano puede volver a alquilar.

    Es idempotente. Después, `MantenimientoService.recargarBaterias` la recarga (4 h de 0 a 100 %, RN-BIC-03).

**Estados por los que pasa la bici** (figura 3):
sin asignar → preasignada → asignada a municipio → en estación → alquilada/en ruta → en estación.

---

## 2. Preguntas probables y respuesta corta

**¿Cómo evitas que alguien confirme un pago sin pagar (anexo 11.3)?**
En `PaymentsService.confirm`, beusu le pregunta a Stripe por el PaymentIntent. Solo acepta si el estado es
`succeeded` y el importe cobrado es el que calculó el servidor. Si no, devuelve 402. El importe nunca lo manda el
cliente y el pago tiene que ser del usuario de la sesión.

**¿Por qué no usas el webhook de Stripe?**
Lo prohíbe el enunciado. El webhook sería la forma "push" de enterarse del pago; nosotros lo hacemos "pull":
preguntamos a Stripe en el momento de confirmar.

**¿Qué pasa si dos ciudadanos alquilan la misma bici a la vez?**
Las dos transacciones ejecutan el mismo UPDATE condicional (`… WHERE alquilada = false`). MySQL bloquea la fila: la
primera la cambia (1 fila) y la segunda ya no cumple el WHERE (0 filas), así que recibe 409. Lo comprobamos con JMeter.

**¿Por qué bloqueo pesimista y no optimista (`@Version`)?**
Hay mucha contención sobre las mismas filas: la misma estación y las mismas bicis libres. Con el optimista, la mitad
de las peticiones fallarían y habría que reintentar; con el pesimista esperan unos milisegundos y salen bien. Además,
para contar la capacidad hay que bloquear la estación mientras se cuenta, y eso el optimista no lo resuelve.

**¿Por qué ordenas los bloqueos por id?**
Si un alquiler va de A a B y otro de B a A, cada uno bloquearía primero su origen y esperaría al otro: interbloqueo.
Bloqueando siempre en el mismo orden, eso no puede pasar. Apareció en la prueba de rendimiento.

**¿Cómo sabe bealquileres quién es el usuario y su municipio?**
No se fía del front: en cada petición manda el token a beusu (`/users/validateSession`), que devuelve email, tipo,
municipio y si ha pagado la cuota (RT-AUT-02, sección 9.1).

**¿Cómo se llaman los backends entre sí sin token de usuario?**
Con una clave compartida (`internal.api-key`) en la cabecera `X-Internal-Key`. La comprueba `InternalKeyInterceptor`
en `/api/internal/**`.

**¿Qué pasa si idee.es (o Stripe, o el simulador) está caído?**
Cada cliente tiene timeouts configurables: se responde 504 o 503 con un mensaje, nunca se deja nada a medias y no hace
falta reiniciar nada. Ver DA-EXT-01 en `decisiones-diseno.md`.

**¿Qué guarda el registro de peticiones y por qué no la URL completa?**
`RequestLogInterceptor` guarda la hora, el método, la ruta (sin la query string), el código de respuesta y la
duración. La query se omite porque ahí pueden ir tokens (`?sessionToken=`, `?token=`), y RC-SEC-05 prohíbe
registrarlos.

**¿Cómo se guarda la contraseña?**
Con BCrypt (`PasswordEncoder`): un hash con sal, nunca el texto (RC-SEC-01).

**¿Cómo funciona el doble factor?**
Con TOTP (Google Authenticator). Al activarlo se genera un secreto y un QR (`otpauth://`). En el login, si la cuenta
tiene 2FA, beusu responde `requires2FA` sin token hasta que llega un código válido.

**¿Dónde se guarda la firma?**
En la tabla `Firma` de la BD de usuarios, como PNG. beusu comprueba que es un PNG real (cabecera y tamaño) y feus la
pide con `GET /users/firma` y la muestra tras cada login.

**¿Cómo consigues que el Cucumber sea reejecutable?**
Los Antecedentes preparan todo a través de la API: un ciudadano nuevo cada vez, estaciones con hueco y bicis. No hace
falta tocar la BD a mano.

**¿Por qué la ruta a pie usa OSRM y no CartoCiudad?**
Lo probamos: CartoCiudad devuelve la misma ruta con `vehicle=WALK` que con `CAR`. OSRM con el perfil `foot` sí calcula
una ruta de peatón.

---

## 3. Limitaciones conocidas (mejor decirlas tú antes de que te pregunten)

- **El simulador guarda los trayectos en memoria.** Si se reinicia a mitad de un trayecto, esa bici no llega y el
  alquiler se queda EN_CURSO, así que el ciudadano no puede volver a alquilar. *Mejora:* al arrancar, que el simulador
  pida a bealquileres los alquileres en curso y los retome, o un proceso que cierre los que lleven demasiado tiempo
  abiertos.
- **Si bealquileres sigue caído después de los 6 reintentos de *Dejar*** (unos 2 minutos), la devolución se pierde
  por el mismo motivo. *Mejora:* guardar el aviso pendiente y reintentarlo más tarde (patrón *outbox*).
- **Pagos simulados** (`app.payments.simulado=true`): solo para desarrollo y pruebas. Con claves `sk_test_` se usa
  Stripe de verdad.
- **El 402** es un código "reservado" en RFC 9110. Lo usamos por su significado; si el profesor prefiere el estándar
  estricto, la alternativa es 403.
