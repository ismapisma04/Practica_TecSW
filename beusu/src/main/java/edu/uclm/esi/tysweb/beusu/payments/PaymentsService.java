package edu.uclm.esi.tysweb.beusu.payments;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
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
 *  2.3 prepay  : se crea el PaymentIntent y se devuelve el client_secret al front.
 *  4.1         : el front cobra la tarjeta directamente contra Stripe.
 *  4.3 confirm : beusu PREGUNTA A STRIPE si el PaymentIntent está cobrado y por qué
 *                importe. Solo entonces asigna las bicis o marca la cuota pagada.
 * El importe nunca lo pone el cliente: sale de bealquileres (compra) o de la
 * configuración (cuota).
 */
@Service
public class PaymentsService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentsService.class);

    private final PagoDao dao;
    private final StripeGateway stripe;
    private final BealquileresClient bealquileres;
    private final UsersService usersService;
    private final long cuotaCentimos;

    public PaymentsService(PagoDao dao, StripeGateway stripe, BealquileresClient bealquileres,
            UsersService usersService, @Value("${app.payments.cuota-ciudadano-euros:100}") long cuotaEuros) {
        this.dao = dao;
        this.stripe = stripe;
        this.bealquileres = bealquileres;
        this.usersService = usersService;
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

    public ConfirmResponse confirm(User user, String pagoId) {
        Pago pago = dao.findById(pagoId == null ? "" : pagoId)
                .filter(p -> p.getEmail().equals(user.getEmail()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pago no encontrado"));
        if (Pago.CONFIRMADO.equals(pago.getEstado()))
            return new ConfirmResponse(pago.getId(), pago.getEstado(), "El pago ya estaba confirmado");
        if (!Pago.PENDIENTE.equals(pago.getEstado()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El pago no está pendiente");

        // Antifraude (anexo 11.3): no basta con que el cliente diga que ha pagado
        if (!stripe.estaCobrado(pago.getPaymentIntentId(), pago.getImporteCentimos()))
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "El pago no se ha completado");

        if (Pago.CUOTA.equals(pago.getConcepto())) {
            usersService.marcarCuotaPagada(user.getEmail());
        } else if (!bealquileres.confirmarCompra(pago.getReferencia())) {
            // La preasignación caducó y las bicis ya no están: se devuelve el dinero
            stripe.reembolsar(pago.getPaymentIntentId());
            pago.setEstado(Pago.REEMBOLSADO);
            dao.save(pago);
            LOGGER.warn("Compra {} caducada al confirmar el pago {}: reembolsado", pago.getReferencia(), pago.getId());
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La reserva de bicicletas caducó antes de confirmar el pago. Se ha devuelto el importe.");
        }
        // Si bealquileres no está disponible, confirmarCompra lanza 503 y el pago sigue
        // PENDIENTE: se puede reintentar la confirmación más tarde (RC-DISP-02)
        pago.setEstado(Pago.CONFIRMADO);
        pago.setConfirmado(Instant.now());
        dao.save(pago);
        return new ConfirmResponse(pago.getId(), pago.getEstado(), "Pago confirmado");
    }
}
