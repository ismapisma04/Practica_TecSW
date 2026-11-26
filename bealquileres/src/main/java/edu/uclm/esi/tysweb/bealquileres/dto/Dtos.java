package edu.uclm.esi.tysweb.bealquileres.dto;

import java.time.Instant;
import java.util.List;

/** DTOs de estaciones, compras y alquileres. */
public final class Dtos {
    private Dtos() { }

    public record PuntoInteresDto(String id, String nombre, Double latitud, Double longitud, boolean ocupado) { }

    public record MunicipioInfoDto(String municipio, boolean cargado, long puntosDeInteres,
            Double latitud, Double longitud) { }

    public record NuevaEstacionRequest(String featureId, Integer capacidad, String nombre) { }

    public record EstacionDto(Long id, String nombre, String municipio, Double latitud, Double longitud,
            int capacidad, long aparcadas, long enCamino, long disponibles, Double distanciaMetros) { }

    /** Punto extra de feus: estaciones del municipio en el que está el ciudadano. */
    public record EstacionesMunicipioDto(String municipio, List<EstacionDto> estaciones) { }

    /** Ruta caminando: puntos [lat, lon] para dibujarla en el mapa. */
    public record RutaAPieDto(double distanciaMetros, double duracionSegundos, List<double[]> puntos) { }

    public record UbicarRequest(List<Long> vehiculoIds) { }

    public record EstadoVehiculoRequest(Boolean activo, String observacion) { }

    public record PrerreservaRequest(Integer cantidad) { }

    public record CompraDto(String id, String municipio, int cantidad, long importeCentimos,
            String estado, Instant expira) { }

    public record PrecioDto(long precioEuros, int minutosPreasignacion, long libres) { }

    public record AlquilarRequest(Long vehiculoId, Long destinoId) { }

    public record AlquilerDto(Long id, String estado, String matricula, Long vehiculoId,
            String origen, String destino, Double destinoLatitud, Double destinoLongitud,
            Instant inicio, Instant fin, Double bateriaInicial, Double bateriaFinal, Double distanciaMetros) { }

    /** Notificación del simulador al llegar a destino (caso de uso Dejar) */
    public record DejarRequest(Double distanciaMetros, Double bateria) { }
}
