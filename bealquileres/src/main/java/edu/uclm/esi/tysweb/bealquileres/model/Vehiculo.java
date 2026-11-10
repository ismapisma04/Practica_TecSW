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

@Entity 
public class Vehiculo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Double latitud;
    private Double longitud;

    private Double distanciaTotal = 0.0;
    private Double bateria = 100.0;

    private Boolean activo = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "municipio_id", nullable = true)
    private Municipio municipio;

    /** Estación en la que está aparcada (null si no está ubicada o está en ruta) */
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "estacion_id", nullable = true)
    private Estacion estacion;

    /** Preasignación temporal (RN-COM-02): no null mientras la compra no esté pagada */
    private Instant preasignadoHasta;
    @Column(length = 36)
    private String compraId;

    /** true mientras un ciudadano la tiene alquilada (en ruta) */
    private Boolean alquilada = false;

    /** Observación administrativa: pinchada, robada... (Gestionar bicicleta) */
    private String observacion;

    public Estacion getEstacion() { return estacion; }
    public void setEstacion(Estacion estacion) { this.estacion = estacion; }
    public Instant getPreasignadoHasta() { return preasignadoHasta; }
    public void setPreasignadoHasta(Instant preasignadoHasta) { this.preasignadoHasta = preasignadoHasta; }
    public String getCompraId() { return compraId; }
    public void setCompraId(String compraId) { this.compraId = compraId; }
    public boolean isAlquilada() { return Boolean.TRUE.equals(alquilada); }
    public void setAlquilada(boolean alquilada) { this.alquilada = alquilada; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    /** Asignada definitivamente al municipio (comprada y pagada) */
    public boolean isAsignadaDefinitiva() { return municipio != null && preasignadoHasta == null; }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public Double getDistanciaTotal() {
        return distanciaTotal;
    }

    public void setDistanciaTotal(Double distanciaTotal) {
        this.distanciaTotal = distanciaTotal;
    }

    public Double getBateria() {
        return bateria;
    }

    public void setBateria(Double bateria) {
        this.bateria = bateria;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public String getMatricula() {
        return String.format("%04d", this.id);
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }
}
