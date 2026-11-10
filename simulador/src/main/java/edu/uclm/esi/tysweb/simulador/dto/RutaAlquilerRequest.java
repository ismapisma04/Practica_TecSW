package edu.uclm.esi.tysweb.simulador.dto;

/** Petición de bealquileres al alquilar (paso 8 del caso de uso Alquilar). */
public record RutaAlquilerRequest(Long alquilerId, long matricula, String municipio,
        Punto origen, Punto destino, Double bateria) {

    public record Punto(Double latitud, Double longitud, String nombre) { }
}
