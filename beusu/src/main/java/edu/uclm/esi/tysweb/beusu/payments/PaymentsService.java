package edu.uclm.esi.tysweb.beusu.payments;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dao.PagoDao;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.CompraInfo;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.ConfirmResponse;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PaymentsConfig;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PrepayRequest;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PrepayResponse;
import edu.uclm.esi.tysweb.beusu.model.Pago;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.services.UsersService;

/**
 * Caso de uso de pago (anexo 11.3, DA-PAG-01), sin webhook de Stripe:
 *  2.3 prepay  : bealquileres renueva la preasignación (se comprueba que sigue vigente
 *                ANTES de cobrar), se crea el PaymentIntent y se devuelve el client_secret.
 *  4.1         : el front cobra la tarjeta directamente contra Stripe.
 *  4.3 confirm : beusu PREGUNTA A STRIPE si el PaymentIntent está cobrado y por qué
 *                importe. Solo entonces asigna las bicis o marca la cuota pagada.
 * El importe nunca lo pone el cliente: sale de bealquileres (compra) o de la
 * configuración (cuota).
 *
 * Reconciliación: si el usuario paga y cierra el navegador antes de llamar a confirm,
 * una tarea periódica pregunta a Stripe por los pagos pendientes y los confirma ella,
 * antes de que caduque la preasignación de las bicis.
 */
@Service
public class PaymentsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentsService.class);

    /** Margen para no adelantarse al front, que normalmente confirma en segundos. */
    private static final Duration ESPERA_ANTES_DE_RECONCILIAR = Duration.ofMinutes(2);
    private static final Duration VENTANA_RECONCILIACION = Duration.ofHours(24);

    private final PagoDao dao;
    private final StripeGateway stripe;
    private final BealquileresClient bealquileres;
    private final UsersService usersService;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final long cuotaCentimos;

    public PaymentsService(PagoDao dao, StripeGateway stripe, BealquileresClient bealquileres,
            UsersService usersService, PlatformTransactionManager txManager, Clock clock,
            @Value("${app.payments.cuota-ciudadano-euros:100}") long cuotaEuros) {
        this.dao = dao;
        this.stripe = stripe;
        this.bealquileres = bealquileres;
        this.usersService = usersService;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
        this.cuotaCentimos = cuotaEuros * 100;
    }

    public PaymentsConfig config() {
        return new PaymentsConfig(stripe.getPublicKey(), stripe.isSimulado(), cuotaCentimos);
    }

    public PrepayResponse prepay(User user, PrepayRequest req) {
        Pago pago;
        if (Pago.CUOTA.equals(req.concepto())) {
            if (!user.isCiudadano())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo los ciudadanos pagan la cuota");
            if (user.isCuotaPagada())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuota ya está pagada");
            pago = new Pago(user.getEmail(), Pago.CUOTA, null, cuotaCentimos);
        } else if (Pago.COMPRA_BICIS.equals(req.concepto())) {
            if (user.isCiudadano())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo los ayuntamientos compran bicicletas");
            if (req.compraId() == null || req.compraId().isBlank())
                throw new IllegalArgumentException("Falta la compra a pagar");
            CompraInfo compra = bealquileres.getCompra(req.compraId());
            // Sección 9.1: la compra debe ser del municipio del empleado autenticado
            if (!compra.municipio().equals(user.getMunicipio()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La compra no es de tu municipio");
            if (!"PREASIGNADA".equals(compra.estado()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La compra ya no está pendiente de pago");
            // Antes de cobrar: la preasignación debe seguir vigente, y se renueva para que
            // el empleado tenga el tiempo completo para pagar (409 si ya caducó)
            compra = bealquileres.renovarCompra(compra.id());
            pago = new Pago(user.getEmail(), Pago.COMPRA_BICIS, compra.id(), compra.importeCentimos());
        } else {
            throw new IllegalArgumentException("Concepto de pago desconocido");
        }

        String descripcion = Pago.CUOTA.equals(pago.getConcepto())
                ? "Cuota de alta eBici"
                : "Compra de bicicletas (" + user.getMunicipio() + ")";
        StripeGateway.Intento intento = stripe.crear(pago.getImporteCentimos(), pago.getId(), descripcion);
        pago.setPaymentIntentId(intento.paymentIntentId());
        pago.setSimulado(stripe.isSimulado());
        dao.save(pago);
        return new PrepayResponse(pago.getId(), intento.clientSecret(), pago.getImporteCentimos(),
                stripe.getPublicKey(), stripe.isSimulado());
    }

    private enum Resultado { CONFIRMADO, YA_CONFIRMADO, REEMBOLSADO, NO_COBRADO }

    public ConfirmResponse confirm(User user, String pagoId) {
        Resultado r = procesar(pagoId == null ? "" : pagoId, user.getEmail());
        return switch (r) {
            case YA_CONFIRMADO -> new ConfirmResponse(pagoId, Pago.CONFIRMADO, "El pago ya estaba confirmado");
            case CONFIRMADO -> new ConfirmResponse(pagoId, Pago.CONFIRMADO, "Pago confirmado");
            case REEMBOLSADO -> throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La reserva de bicicletas caducó antes de confirmar el pago. Se ha devuelto el importe.");
            case NO_COBRADO -> throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "El pago no se ha completado");
        };
    }

    /**
     * Confirma un pago dentro de una transacción con el pago bloqueado, así es idempotente
     * aunque lo confirmen a la vez el front y la reconciliación: se asigna una sola vez.
     *
     * @param email dueño esperado (el usuario del token) o null en la reconciliación.
     *              Si Stripe aún no lo ha cobrado devuelve NO_COBRADO y el pago sigue pendiente.
     */
    private Resultado procesar(String pagoId, String email) {
        return tx.execute(status -> {
            Pago pago = dao.findByIdParaActualizar(pagoId)
                    .filter(p -> email == null || p.getEmail().equals(email))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pago no encontrado"));
            if (Pago.CONFIRMADO.equals(pago.getEstado()))
                return Resultado.YA_CONFIRMADO;
            if (!Pago.PENDIENTE.equals(pago.getEstado()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El pago no está pendiente");

            // Antifraude (anexo 11.3): no basta con que el cliente diga que ha pagado. Stripe
            // dice si el PaymentIntent está "succeeded" y si el importe cobrado es el esperado
            if (!stripe.estaCobrado(pago.getPaymentIntentId(), pago.getImporteCentimos()))
                return Resultado.NO_COBRADO;

            if (Pago.CUOTA.equals(pago.getConcepto())) {
                usersService.marcarCuotaPagada(pago.getEmail());
            } else if (!bealquileres.confirmarCompra(pago.getReferencia())) {
                // La preasignación caducó y las bicis ya no están: se devuelve el dinero
                stripe.reembolsar(pago.getPaymentIntentId());
                pago.setEstado(Pago.REEMBOLSADO);
                dao.save(pago);
                LOGGER.warn("Compra {} caducada al confirmar el pago {}: reembolsado", pago.getReferencia(), pago.getId());
                return Resultado.REEMBOLSADO;
            }
            // Si bealquileres no está disponible, confirmarCompra lanza 503, se hace rollback
            // y el pago sigue PENDIENTE: se reintenta después (RC-DISP-02)
            pago.setEstado(Pago.CONFIRMADO);
            pago.setConfirmado(Instant.now(clock));
            dao.save(pago);
            return Resultado.CONFIRMADO;
        });
    }

    /**
     * Reconciliación (anexo 11.3, caso "el usuario paga y cierra el navegador"): cada
     * minuto se pregunta a Stripe por los pagos que llevan más de 2 minutos pendientes.
     * Los cobrados se confirman aquí; como la preasignación se renovó al empezar el pago,
     * esto ocurre antes de que se liberen las bicis. Con pagos simulados no hay nada que
     * reconciliar (no existe un cobro real que consultar).
     */
    @Scheduled(fixedDelayString = "${app.payments.reconciliacion-ms:60000}", initialDelay = 30_000)
    public void reconciliar() {
        if (stripe.isSimulado()) return;
        Instant ahora = Instant.now(clock);
        List<String> pendientes = dao.pendientesEntre(ahora.minus(VENTANA_RECONCILIACION),
                ahora.minus(ESPERA_ANTES_DE_RECONCILIAR));
        for (String id : pendientes) {
            try {
                Resultado r = procesar(id, null);
                if (r != Resultado.NO_COBRADO)
                    LOGGER.info("Reconciliación: pago {} -> {}", id, r);
            } catch (RuntimeException e) {
                // Stripe o bealquileres no disponibles: se reintenta en la siguiente pasada
                LOGGER.warn("Reconciliación del pago {} aplazada: {}", id, e.getMessage());
            }
        }
    }
}
