package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;
import edu.uclm.esi.tysweb.bealquileres.auth.Roles;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.CompraDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstadoVehiculoRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.PrecioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.PrerreservaRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.services.CompraService;
import edu.uclm.esi.tysweb.bealquileres.services.VehiculoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** VehiculoController del anexo 11.3 y casos de uso Comprar y Gestionar bicicleta. */
@RestController
@RequestMapping("/api/vehiculos")
@Tag(name = "Vehículos", description = "Operaciones relacionadas con la gestión de vehículos")
public class VehiculoController {

    private final VehiculoService service;
    private final CompraService compraService;

    public VehiculoController(VehiculoService service, CompraService compraService) {
        this.service = service;
        this.compraService = compraService;
    }

    @PostMapping("/createVehicles")
    @Operation(summary = "Crea un lote de vehículos (hasta 5 a la vez)")
    public void createVehicles(@RequestBody Integer numberOfVehicles,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        Roles.municipioDeEmpleado(usuario);
        if (numberOfVehicles == null || numberOfVehicles < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El número de vehículos debe ser al menos 1");
        if (numberOfVehicles > 5)
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Demasiados vehículos. Se admiten hasta 5");
        this.service.createVehicles(numberOfVehicles);
    }

    @GetMapping("/getVehiculos")
    @Operation(summary = "Devuelve el listado de todos los vehículos")
    public List<VehiculoDto> getVehiculos(@RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        Roles.municipioDeEmpleado(usuario);
        return this.service.getVehiculos();
    }

    @GetMapping("/mios")
    @Operation(summary = "Bicicletas del municipio del empleado")
    public List<VehiculoDto> mios(@RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        return this.service.delMunicipio(Roles.municipioDeEmpleado(usuario));
    }

    /** Mensaje 1.1 del anexo: getPrecioDeBicicleta() */
    @GetMapping("/precio")
    @Operation(summary = "Precio de cada bicicleta y bicicletas libres")
    public PrecioDto precio() {
        return compraService.precio();
    }

    /** Mensaje 2.1 del anexo: prerreservar(cantidad) */
    @PostMapping("/prerreservar")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Preasigna temporalmente bicicletas libres al municipio del empleado")
    public CompraDto prerreservar(@RequestBody PrerreservaRequest req,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        return compraService.prerreservar(Roles.municipioDeEmpleado(usuario), usuario.email(), req.cantidad());
    }

    @PutMapping("/{id}/estado")
    @Operation(summary = "Gestionar bicicleta: activa / no activa y observación")
    public VehiculoDto estado(@PathVariable Long id, @RequestBody EstadoVehiculoRequest req,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        return service.cambiarEstado(Roles.municipioDeEmpleado(usuario), id, req);
    }
}
