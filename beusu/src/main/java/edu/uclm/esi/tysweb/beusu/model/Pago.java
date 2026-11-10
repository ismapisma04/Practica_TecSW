package edu.uclm.esi.tysweb.beusu.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * Pago iniciado por un usuario (la "Compra" del diagrama del anexo 11.3).
 * concepto COMPRA_BICIS: referencia = id de la compra preasignada en bealquileres.
 * concepto CUOTA: cuota única de 100 euros del ciudadano (RN-CIU-02).
 */
@Entity
public class Pago {

    public static final String COMPRA_BICIS = "COMPRA_BICIS";
    public static final String CUOTA = "CUOTA";

    public static final String PENDIENTE = "PENDIENTE";
    public static final String CONFIRMADO = "CONFIRMADO";
    public static final String REEMBOLSADO = "REEMBOLSADO";

    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(nullable = false)
    private String email;
    @Column(length = 20, nullable = false)
    private String concepto;
    @Column(length = 36)
    private String referencia;
    private long importeCentimos;
    @Column(length = 64)
    private String paymentIntentId;
    @Column(length = 16, nullable = false)
    private String estado = PENDIENTE;
    private boolean simulado;
    private Instant creado = Instant.now();
    private Instant confirmado;

    protected Pago() { }

    public Pago(String email, String concepto, String referencia, long importeCentimos) {
        this.email = email;
        this.concepto = concepto;
        this.referencia = referencia;
        this.importeCentimos = importeCentimos;
    }

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getConcepto() { return concepto; }
    public String getReferencia() { return referencia; }
    public long getImporteCentimos() { return importeCentimos; }
    public String getPaymentIntentId() { return paymentIntentId; }
    public void setPaymentIntentId(String paymentIntentId) { this.paymentIntentId = paymentIntentId; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public boolean isSimulado() { return simulado; }
    public void setSimulado(boolean simulado) { this.simulado = simulado; }
    public Instant getCreado() { return creado; }
    public Instant getConfirmado() { return confirmado; }
    public void setConfirmado(Instant confirmado) { this.confirmado = confirmado; }
}
