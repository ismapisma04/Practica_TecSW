package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Compra / preasignación de bicicletas (sección 4.4): PREASIGNADA -> CONFIRMADA | CADUCADA. */
@Entity
public class Compra {

    public static final String PREASIGNADA = "PREASIGNADA";
    public static final String CONFIRMADA = "CONFIRMADA";
    public static final String CADUCADA = "CADUCADA";

    @Id @Column(length = 36)
    private String id = UUID.randomUUID().toString();
    @Column(nullable = false)
    private String municipio;
    private String emailEmpleado;
    private int cantidad;
    private long importeCentimos;
    @Column(length = 16, nullable = false)
    private String estado = PREASIGNADA;
    private Instant creada = Instant.now();
    private Instant expira;
    private Instant confirmada;

    public String getId() { return id; }
    public String getMunicipio() { return municipio; }
    public void setMunicipio(String municipio) { this.municipio = municipio; }
    public String getEmailEmpleado() { return emailEmpleado; }
    public void setEmailEmpleado(String emailEmpleado) { this.emailEmpleado = emailEmpleado; }
    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }
    public long getImporteCentimos() { return importeCentimos; }
    public void setImporteCentimos(long importeCentimos) { this.importeCentimos = importeCentimos; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public Instant getCreada() { return creada; }
    public Instant getExpira() { return expira; }
    public void setExpira(Instant expira) { this.expira = expira; }
    public Instant getConfirmada() { return confirmada; }
    public void setConfirmada(Instant confirmada) { this.confirmada = confirmada; }
}
