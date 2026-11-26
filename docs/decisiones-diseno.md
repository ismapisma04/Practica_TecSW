# Decisiones de diseño (sección 10 del enunciado)

Este documento justifica las decisiones que el enunciado deja abiertas: DA-HTTP-01, DA-EXT-01, DA-CON-01,
DA-PAG-01 y DA-ERR-01. Cada una indica dónde está implementada.

---

## DA-HTTP-01 · Códigos de estado HTTP

**Criterio general.** El mismo en beusu, bealquileres y el simulador:

| Código | Significado que le damos | Pregunta que responde |
|---|---|---|
| **400** Bad Request | La petición está mal formada o sus datos no son válidos | "¿Me has pedido algo con sentido?" |
| **401** Unauthorized | No hay una identidad válida | "¿Sé quién eres?" |
| **402** Payment Required | Falta un pago que es requisito de la operación | "¿Has pagado lo necesario?" |
| **403** Forbidden | Sé quién eres, pero esa operación o ese recurso no son tuyos | "¿Puedes hacer esto?" |
| **404** Not Found | El recurso pedido no existe | "¿Existe lo que pides?" |
| **409** Conflict | La petición es válida, pero choca con el estado actual del recurso | "¿Se puede hacer *ahora*?" |
| **410** Gone | El recurso existió pero ya no está disponible y no volverá | "¿Sigue valiendo?" |
| **5XX** | Fallo nuestro o de una dependencia (502, 503, 504); nunca por culpa del cliente | |

### Escenarios alternativos del enunciado

| Caso de uso · escenario | Código | Justificación |
|---|---|---|
| Registro · alt. 2: la cuenta ya existe y está activa | **409** | El email es correcto, pero el recurso "cuenta" ya está en un estado (activa) incompatible con crearla. No es 400 porque los datos no tienen nada mal. |
| Registro · alt. 3: el municipio no existe | **404** | Lo exige el enunciado. idee.es no encuentra ese municipio. |
| Registro · falla el envío del correo | **503** | La cuenta no se guarda (rollback, RC-REL-01) y se avisa de que se reintente. El fallo no es del cliente. |
| Confirmar cuenta · alt. 1: token caducado | **410** | El token existió pero ha caducado y no volverá a valer: hay que registrarse de nuevo. Separarlo del 404 permite que el front diga exactamente eso. |
| Confirmar cuenta · alt. 2: la cuenta ya estaba activa | **409** | El token es correcto, pero la cuenta ya está confirmada (estado incompatible). |
| Confirmar cuenta · el token no existe | **404** | |
| Login · credenciales incorrectas | **401** | Es el caso típico de "no sé quién eres". Se usa **el mismo mensaje** si el email no existe que si la contraseña es incorrecta, para no revelar qué cuentas existen. |
| Login · cuenta sin confirmar | **403** | Solo se comprueba *después* de validar la contraseña: la identidad es correcta, pero la cuenta todavía no puede usarse (RN-CUE-01). Como hace falta saber la contraseña, no revela nada a un tercero. |
| Login · código 2FA incorrecto | **401** | Falta el segundo factor de identidad. |
| Solicitar nueva contraseña (exista o no el correo) | **204** siempre | RC-SEC-03: la respuesta es idéntica, y también si falla el envío del correo. |
| Crear nueva contraseña · token caducado o inexistente | **400**, mismo mensaje | El enunciado pide no revelar cuál de las dos cosas pasa. Por eso no se usa 404/410 aquí, aunque sí en Confirmar cuenta. |
| Cualquier caso protegido de bealquileres · token no válido | **401** | bealquileres pregunta a beusu (RT-AUT-02). Cualquier 4XX de beusu se traduce en 401. |
| Especificar municipio · alt. 2: ya está cargado | **409** | El recurso ya existe. Si dos empleados lo cargan a la vez, la restricción UNIQUE deja pasar solo una carga y la otra recibe 409. |
| Ubicar estación / Comprar / Ubicar bicis · municipio sin cargar (RN-MUN-01) | **409** | La petición sería válida si el municipio estuviera cargado: es un problema de estado. No es 404 porque lo que se pide (crear la estación) no es un recurso inexistente. No es 412 porque ese código es para cabeceras condicionales (`If-Match`). |
| Ubicar estación · punto de interés de otro municipio (RN-EST-01) | **403** | El punto existe, pero no es tuyo. El municipio del empleado lo da beusu (sección 9.1). |
| Ubicar estación · ya hay una estación en ese punto | **409** | |
| Comprar bicicletas · no hay suficientes bicis libres | **409** | Depende del estado del inventario, no de la petición. Si se libera alguna preasignación, la misma petición funcionará. |
| Comprar bicicletas · la preasignación caducó antes de confirmar el pago | **409** | Además beusu **devuelve el dinero** (reembolso en Stripe). |
| Ubicar bicis · estación sin hueco (RN-EST-03, RC-CON-02) | **409** | |
| Ubicar bicis · bici o estación de otro municipio | **403** | |
| Ubicar bicis · bici preasignada (falta el pago) o alquilada | **409** | |
| Gestionar bicicleta · bici de otro municipio | **403** | |
| Alquilar · el ciudadano no ha pagado la cuota (RN-ALQ-02) | **402** | Es literalmente lo que significa el código: lo que falta es un pago. RFC 9110 lo deja "reservado", pero su semántica encaja exactamente y el front muestra el mensaje y el botón de pago. La alternativa sería 403. |
| Alquilar · el ciudadano tiene una bici sin devolver (RN-ALQ-02) | **409** | Choca con el estado (un alquiler abierto). |
| Alquilar · bici no disponible, alquilada por otro a la vez (RC-CON-01) o estación de destino llena | **409** | |
| Alquilar · destino igual al origen o de otro municipio | **400** | Petición sin sentido, sea cual sea el estado. |
| Alquilar · empleado intentando alquilar (o ciudadano en un caso del empleado) | **403** | Identidad correcta, rol incorrecto. |
| Pago · confirmar un pago que Stripe no ha cobrado | **402** | Es el antifraude del anexo 11.3 (ver DA-PAG-01). |
| Pago · la compra no es del municipio del empleado | **403** | |
| La BD aborta la transacción por interbloqueo | **409** | Ya se ha hecho rollback y no queda nada a medias. El cliente puede reintentar. |

### Dependencias externas (5XX)

| Situación | Código |
|---|---|
| idee.es, servicio de rutas: no responde dentro del timeout | **504** Gateway Timeout |
| idee.es, Stripe, correo, beusu (visto desde bealquileres), bealquileres (visto desde beusu), simulador, servicio de rutas: error o no disponible | **503** Service Unavailable |
| Simulador: CartoCiudad no devuelve ruta | **502** Bad Gateway |
| Error inesperado | **500**, con un mensaje genérico. La traza solo va al log del servidor (RC-REL-02). |

---

## DA-EXT-01 · Fallos y tiempos de espera en servicios externos

1. **Timeouts configurables (RC-PER-02).** Cada cliente HTTP tiene timeout de conexión y de lectura en
   `application.properties`, sobreescribibles por variable de entorno:
   `idee.*-timeout-ms`, `beusu.*-timeout-ms`, `simulador.*-timeout-ms` y `rutas.*-timeout-ms`.
2. **Traducción a respuestas controladas.** Un timeout se convierte en 504 y un error de la dependencia en 503, con
   un mensaje para el usuario y sin trazas.
3. **No dejar estados parciales (RC-REL-01).** Se aplican tres patrones según el caso:
   - **Primero llamar, después escribir.** *Especificar municipio* descarga todos los puntos de idee.es y solo
     entonces los guarda, en una única transacción. Si idee.es falla, no queda un municipio a medio cargar.
   - **Llamada dentro de la transacción.** En *Alquilar*, si el simulador no puede iniciar el trayecto, la excepción
     deshace la retirada de la bici y el alquiler. En *Registro*, si el correo falla, no se guarda la cuenta ni la firma.
   - **Si no es crítico, no se deshace.** El correo informativo de "cuenta confirmada" se registra en el log si falla,
     pero la cuenta queda confirmada.
4. **Reintentos e idempotencia.** El simulador avisa de *Dejar* con hasta 6 intentos y espera creciente
   (2 s, 4 s, 8 s…). `dejar` en bealquileres es idempotente: un segundo aviso no procesa nada. La confirmación de
   un pago también es idempotente: si bealquileres está caído, el pago queda PENDIENTE y se puede volver a confirmar.
5. **Recuperación sin reiniciar (RC-DISP-01/02).** No se guarda ningún estado del tipo "servicio caído". Cada
   petición nueva vuelve a intentarlo. El mapa de feayto reconecta el WebSocket con espera creciente (hasta 15 s).
   Si cae el servicio de rutas a pie, el mapa y el alquiler siguen funcionando.

---

## DA-CON-01 · Concurrencia

Mecanismo elegido: **bloqueo pesimista en la base de datos** (`SELECT … FOR UPDATE` mediante
`@Lock(PESSIMISTIC_WRITE)`), **UPDATE condicional** y **restricciones UNIQUE**. Todo dentro de transacciones
`@Transactional`. Se eligió la BD, y no un `synchronized` en Java, porque también funciona si hay varias instancias del
backend, y porque el bloqueo se libera solo con el commit o el rollback.

| Requisito | Cómo se garantiza | Dónde |
|---|---|---|
| **RC-CON-01**: dos ciudadanos no alquilan la misma bici | `UPDATE vehiculo SET alquilada=true, estacion=null WHERE id=? AND estacion=? AND alquilada=false AND activo=true`. Solo una de las dos transacciones obtiene "1 fila modificada"; la otra recibe 409. Además, la columna `abiertoPor` es UNIQUE, así que un mismo ciudadano no puede abrir dos alquileres aunque pulse dos veces. | `VehiculoDao.retirarParaAlquiler`, `Alquiler.abiertoPor` |
| **RC-CON-02**: no superar la capacidad | La fila de la estación se bloquea mientras se cuenta su ocupación y se ocupa. La ocupación incluye las bicis que van **de camino** a ella, porque ya tienen el hueco reservado. En *Alquilar* se bloquean origen y destino **siempre en orden de id**: así se evitó un interbloqueo A→B / B→A que apareció en la prueba de JMeter. | `EstacionDao.findByIdParaActualizar`, `EstacionService.ubicar`, `AlquilerService.alquilar` |
| **RC-CON-03**: una bici no se preasigna a dos compras | Las bicis libres se leen con `FOR UPDATE` hasta el commit, y la segunda compra espera a que termine la primera. | `VehiculoDao.findLibresParaPreasignar` |
| Red de seguridad | Si MySQL aborta por interbloqueo, ya ha deshecho todo y se responde 409 en lugar de 500. | `GlobalExceptionHandler` de bealquileres |

**Verificación:** la prueba de JMeter (`perf/alquiler-concurrente.jmx`) lanza N ciudadanos a la vez sobre bicis al
azar y comprueba que solo hay respuestas 201 o 409, que ninguna bici se alquila dos veces y que se cumple RC-PER-01.

---

## DA-PAG-01 · Pago (anexo 11.3) sin webhook de Stripe

Se sigue el diagrama del anexo: **precio → prerreservar → prepay → cobro en Stripe → confirm**.

**El problema que plantea el anexo.** Un usuario podría saltarse el pago y enviar directamente
`POST /payments/confirm` con el id de la transacción.

**Cómo se evita, sin webhook.** En `confirm`, beusu **no se fía del cliente**: pregunta a Stripe por ese
PaymentIntent (`PaymentIntent.retrieve`) y solo da el pago por bueno si:
- su estado es `succeeded`, y
- el importe cobrado (`amount_received`) coincide con el importe que **calculó el servidor**.

Si alguien se salta el cobro, Stripe responde que no está pagado y beusu devuelve **402** sin asignar nada.

Medidas complementarias:
- **El importe nunca lo manda el cliente.** Para una compra lo da bealquileres (precio × cantidad). Para la cuota sale
  de la configuración (100 €).
- **El pago es del usuario autenticado.** `confirm` busca el pago por id *y* por el email de la sesión. Una compra
  solo se paga si es del municipio del empleado (dato de beusu, sección 9.1).
- **El id de pago es nuestro y aleatorio** (UUID), no el `client_secret` de Stripe.
- **Idempotencia.** Confirmar dos veces devuelve "ya confirmado" sin repetir efectos.
- **Preasignación caducada.** Si el pago llega después de los 30 min (RN-COM-02), bealquileres responde 409 y beusu
  **devuelve el dinero** (reembolso en Stripe).
- **Llamada beusu → bealquileres.** Usa una clave interna compartida (`X-Internal-Key`), no el token del usuario.
  Así un usuario no puede llamar él mismo a `/api/internal/compras/{id}/confirmar`.

---

## DA-ERR-01 · Formato uniforme de error

Los dos backends responden todos los errores con el mismo JSON:

```json
{ "timestamp": "2026-11-26T17:36:42.776Z", "status": 409, "error": "Conflict",
  "message": "La estación de destino está llena" }
```

- Un `@RestControllerAdvice` (`GlobalExceptionHandler`) en cada backend convierte las excepciones:
  - `ResponseStatusException` → su código.
  - `IllegalArgumentException` → 400.
  - Errores de bloqueo → 409.
  - Cualquier otra → 500 con un mensaje genérico, y la traza solo en el log.
- `message` está escrito para el usuario final. Los frontends lo muestran tal cual (`mensajeError()` en `shared.ts`),
  sin depender de trazas internas.
- **Excepción:** el enlace de *Confirmar cuenta* lo abre un navegador, no el front. En ese caso se mantiene el
  código (404, 409 o 410), pero el cuerpo es una página HTML con el mensaje y un botón al registro o al login.
