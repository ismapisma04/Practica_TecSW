package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.http.HttpStatus;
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
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.NuevaEstacionRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.PuntoInteresDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.UbicarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.services.EstacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Ubicar estación y Ubicar bicicletas (empleado de ayuntamiento). */
@RestController
@RequestMapping("/api/estaciones")
@Tag(name = "Estaciones", description = "Estaciones de recarga del municipio")
public class EstacionController {

    private final EstacionService service;

    public EstacionController(EstacionService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Estaciones del municipio del empleado, con su ocupación")
    public List<EstacionDto> listar(@RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        return service.listar(Roles.municipioDeEmpleado(u));
    }

    @GetMapping("/puntos")
    @Operation(summary = "Puntos de interés del municipio donde se puede ubicar una estación")
    public List<PuntoInteresDto> puntos(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "50") int limite,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        return service.puntos(Roles.municipioDeEmpleado(u), q, limite);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ubicar estación en un punto de interés")
    public EstacionDto crear(@RequestBody NuevaEstacionRequest req,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        return service.crear(Roles.municipioDeEmpleado(u), req);
    }

    @PostMapping("/{id}/vehiculos")
    @Operation(summary = "Ubicar bicicletas del municipio en la estación")
    public EstacionDto ubicar(@PathVariable Long id, @RequestBody UbicarRequest req,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto u) {
        return service.ubicar(Roles.municipioDeEmpleado(u), id, req.vehiculoIds());
    }
}
