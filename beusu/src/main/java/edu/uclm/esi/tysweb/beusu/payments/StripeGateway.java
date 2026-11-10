package edu.uclm.esi.tysweb.beusu.payments;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.RefundCreateParams;

/**
 * Acceso a Stripe. SIN webhook (lo exige el enunciado): el servidor consulta el
 * PaymentIntent a Stripe al confirmar, así que un POST /payments/confirm hecho a
 * mano sin haber pagado no sirve de nada (fraude descrito en el anexo 11.3).
 *
 * Modo simulado (app.payments.simulado=true): no llama a Stripe y da los pagos por
 * buenos. Solo para desarrollar sin claves; se activa explícitamente.
 */
@Component
public class StripeGateway {

    /** Lo que necesita el frontend para mostrar el formulario de tarjeta. */
    public record Intento(String paymentIntentId, String clientSecret) { }

    private final String secretKey;
    private final String publicKey;
    private final boolean simulado;

    public StripeGateway(@Value("${stripe.secret-key:}") String secretKey,
            @Value("${stripe.public-key:}") String publicKey,
            @Value("${app.payments.simulado:false}") boolean simulado) {
        this.secretKey = secretKey;
        this.publicKey = publicKey;
        this.simulado = simulado;
    }

    public boolean isSimulado() { return simulado; }

    public String getPublicKey() { return simulado ? "" : publicKey; }

    private RequestOptions options() {
        if (secretKey == null || secretKey.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Los pagos no están configurados (falta stripe.secret-key)");
        return RequestOptions.builder().setApiKey(secretKey).build();
    }

    public Intento crear(long importeCentimos, String pagoId, String descripcion) {
        if (simulado)
            return new Intento("sim_" + pagoId, "sim_secret_" + pagoId);
        try {
            PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                    .setAmount(importeCentimos)
                    .setCurrency("eur")
                    .addPaymentMethodType("card")
                    .setDescription(descripcion)
                    .putMetadata("pagoId", pagoId)
                    .build();
            PaymentIntent pi = PaymentIntent.create(params, options());
            return new Intento(pi.getId(), pi.getClientSecret());
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido iniciar el pago con Stripe. Inténtalo más tarde.");
        }
    }

    /** true solo si Stripe dice que el pago se ha cobrado por el importe esperado. */
    public boolean estaCobrado(String paymentIntentId, long importeCentimos) {
        if (simulado)
            return paymentIntentId != null && paymentIntentId.startsWith("sim_");
        try {
            PaymentIntent pi = PaymentIntent.retrieve(paymentIntentId, options());
            return "succeeded".equals(pi.getStatus()) && pi.getAmountReceived() != null
                    && pi.getAmountReceived() == importeCentimos;
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido comprobar el pago con Stripe. Inténtalo de nuevo.");
        }
    }

    public void reembolsar(String paymentIntentId) {
        if (simulado) return;
        try {
            Refund.create(RefundCreateParams.builder().setPaymentIntent(paymentIntentId).build(), options());
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido devolver el importe. Contacta con soporte.");
        }
    }
}
