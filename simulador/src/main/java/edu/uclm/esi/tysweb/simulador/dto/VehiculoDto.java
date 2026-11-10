package edu.uclm.esi.tysweb.simulador.dto;

/**
 * VehiculoDto. alquilerId != null si es una bici alquilada por un ciudadano
 * (las demás son tráfico simulado).
 */
public record VehiculoDto(String matricula,
        Double latitudOrigen, Double longitudOrigen, String nombreOrigen,
        Double latitudDestino, Double longitudDestino, String nombreDestino,
        Double latitudActual, Double longitudActual, String direccion,
        Double kmh, Double distanciaRecorrida, Double bateria, Long alquilerId) {
}
