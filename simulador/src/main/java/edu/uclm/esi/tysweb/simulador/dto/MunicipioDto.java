package edu.uclm.esi.tysweb.simulador.dto;

/** Double (no double): un municipio sin coordenadas no debe provocar NPE al desempaquetar. */
public record MunicipioDto(String name, Double latitude, Double longitude) {

}
