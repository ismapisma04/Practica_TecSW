package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Alquiler (sección 4.5, Figura 5):
 *   EN_CURSO --(llega a destino)--> DEVUELTO
 *   EN_CURSO --(dura más de app.alquiler-max-minutos)--> EXCEDIDO --(llega a destino)--> DEVUELTO
 * EXCEDIDO es un estado nuevo (RN-ALQ-06): el alquiler sigue abierto, pero se ha avisado
 * por correo al ciudadano de que ha superado la duración máxima.
 */
@Entity
public class Alquiler {

    public static final String EN_CURSO = "EN_CURSO";
    public static final String DEVUELTO = "DEVUELTO";
    public static final String EXCEDIDO = "EXCEDIDO";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String emailCiudadano;

    /**
     * Igual al email mientras el alquiler está EN_CURSO y null al devolverlo. Es UNIQUE:
     * la BD impide que un ciudadano tenga dos alquileres abiertos aunque pulse dos
     * veces a la vez (RN-ALQ-02). MySQL admite varios null en una columna UNIQUE.
     */
    @Column(unique = true)
    private String abiertoPor;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "vehiculo_id")
    private Vehiculo vehiculo;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "origen_id")
    private Estacion origen;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "destino_id")
    private Estacion destino;

    @Column(length = 16, nullable = false)
    private String estado = EN_CURSO;
    private Instant inicio = Instant.now();
    private Instant fin;
    private Double bateriaInicial;
    private Double bateriaFinal;
    private Double distanciaMetros;
    /** Cuándo se avisó por correo de que estaba excedido (null: aún no se ha podido avisar) */
    private Instant avisoExcedido;

    public Long getId() { return id; }
    public String getEmailCiudadano() { return emailCiudadano; }
    public void setEmailCiudadano(String email) { this.emailCiudadano = email; this.abiertoPor = email; }
    public Vehiculo getVehiculo() { return vehiculo; }
    public void setVehiculo(Vehiculo vehiculo) { this.vehiculo = vehiculo; }
    public Estacion getOrigen() { return origen; }
    public void setOrigen(Estacion origen) { this.origen = origen; }
    public Estacion getDestino() { return destino; }
    public void setDestino(Estacion destino) { this.destino = destino; }
    public String getEstado() { return estado; }
    public Instant getInicio() { return inicio; }
    public Instant getFin() { return fin; }
    public Double getBateriaInicial() { return bateriaInicial; }
    public void setBateriaInicial(Double b) { this.bateriaInicial = b; }
    public Double getBateriaFinal() { return bateriaFinal; }
    public Double getDistanciaMetros() { return distanciaMetros; }
    public Instant getAvisoExcedido() { return avisoExcedido; }
    public boolean isAbierto() { return !DEVUELTO.equals(estado); }

    public void devolver(double distanciaMetros, double bateriaFinal) {
        this.estado = DEVUELTO;
        this.fin = Instant.now();
        this.abiertoPor = null;
        this.distanciaMetros = distanciaMetros;
        this.bateriaFinal = bateriaFinal;
    }
}
