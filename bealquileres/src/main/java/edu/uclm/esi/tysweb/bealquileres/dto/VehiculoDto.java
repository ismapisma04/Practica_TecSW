package edu.uclm.esi.tysweb.bealquileres.dto;

import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

public record VehiculoDto(Long id, String matricula, Double latitudActual, Double longitudActual,
    Double distanciaTotal, Double bateria, Boolean activo, String municipio,
    Long estacionId, String estacion, boolean preasignada, boolean alquilada, String observacion,
    Boolean alquilable) {

    /** alquilable = null: no aplica (vistas del empleado). */
    public static VehiculoDto of(Vehiculo v) {
        return of(v, null);
    }

    /** Vista del ciudadano: alquilable = false si la batería está por debajo del mínimo (RN-ALQ-04). */
    public static VehiculoDto of(Vehiculo v, Boolean alquilable) {
        return new VehiculoDto(v.getId(), v.getMatricula(), v.getLatitud(), v.getLongitud(),
                v.getDistanciaTotal(), v.getBateria(), v.getActivo(),
                v.getMunicipio() != null ? v.getMunicipio().getName() : null,
                v.getEstacion() != null ? v.getEstacion().getId() : null,
                v.getEstacion() != null ? v.getEstacion().getNombre() : null,
                v.getPreasignadoHasta() != null, v.isAlquilada(), v.getObservacion(), alquilable);
    }
}
