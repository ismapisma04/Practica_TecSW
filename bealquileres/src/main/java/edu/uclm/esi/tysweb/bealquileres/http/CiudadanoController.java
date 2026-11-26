package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;
import edu.uclm.esi.tysweb.bealquileres.auth.Roles;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.AlquilarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionesMunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.RutaAPieDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.services.AlquilerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Caso de uso Alquilar (ciudadano, feus). */
@RestController
@RequestMapping("/api/ciudadano")
@Tag(name = "Ciudadano", description = "Alquiler de bicicletas")
public class CiudadanoController {

    private final AlquilerService service;

    public CiudadanoController(AlquilerService service) {
        this.service = service;
    }

    @GetMapping("/estaciones")
    @Operation(summary = "Estaciones más cercanas a unas coordenadas")
    public List<EstacionDto> cercanas(@RequestParam double lat, @RequestParam double lon,
            @RequestParam(defaultValue = "8") int max,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        if (Math.abs(lat) > 90 || Math.abs(lon) > 180)
            throw new IllegalArgumentException("Coordenadas no válidas");
        return service.cercanas(lat, lon, max);
    }

    @GetMapping("/municipio/estaciones")
    @Operation(summary = "Estaciones del municipio en el que está el ciudadano (punto extra)")
    public EstacionesMunicipioDto estacionesDelMunicipio(@RequestParam double lat, @RequestParam double lon,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        comprobarCoordenadas(lat, lon);
        return service.estacionesDelMunicipio(lat, lon);
    }

    @GetMapping("/estaciones/{id}/ruta-a-pie")
    @Operation(summary = "Ruta caminando desde la posición del ciudadano hasta una estación (punto extra)")
    public RutaAPieDto rutaAPie(@PathVariable Long id, @RequestParam double lat, @RequestParam double lon,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        comprobarCoordenadas(lat, lon);
        return service.rutaAPie(id, lat, lon);
    }

    private static void comprobarCoordenadas(double lat, double lon) {
        if (Math.abs(lat) > 90 || Math.abs(lon) > 180)
            throw new IllegalArgumentException("Coordenadas no válidas");
    }

    @GetMapping("/estaciones/{id}/vehiculos")
    @Operation(summary = "Bicicletas disponibles en una estación")
    public List<VehiculoDto> disponibles(@PathVariable Long id,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        return service.disponibles(id);
    }

    @GetMapping("/estaciones/{id}/destinos")
    @Operation(summary = "Estaciones de destino posibles desde una estación")
    public List<EstacionDto> destinos(@PathVariable Long id,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        return service.destinos(id);
    }

    @PostMapping("/alquileres")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Alquilar una bicicleta")
    public AlquilerDto alquilar(@RequestBody AlquilarRequest req,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        return service.alquilar(u, req.vehiculoId(), req.destinoId());
    }

    @GetMapping("/alquileres/actual")
    @Operation(summary = "Último alquiler del ciudadano (en curso o devuelto)")
    public ResponseEntity<AlquilerDto> actual(@RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        Roles.ciudadano(u);
        AlquilerDto a = service.actual(u.email());
        return a == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(a);
    }
}
