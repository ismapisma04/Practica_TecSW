package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.services.VehiculoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/vehiculos")
@Tag(
    name = "Vehículos",
    description = "Operaciones relacionadas con la gestión de vehículos"
)
public class VehiculoController {

    @Autowired 
    private VehiculoService service;

    @PostMapping("/createVehicles")
    @Operation(summary = "Crea un lote de vehículos (hasta 5 a la vez)")
    public void createVehicles(@RequestBody Integer numberOfVehicles) {
        if (numberOfVehicles == null || numberOfVehicles < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El número de vehículos debe ser al menos 1");
        if (numberOfVehicles > 5) 
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Demasiados vehículos. Se admiten hasta 5");

        this.service.createVehicles(numberOfVehicles);
    }

    @GetMapping("/getVehiculos")
    @Operation(summary = "Devuelve el listado de vehículos")
    public List<VehiculoDto> getVehiculos() {
        return this.service.getVehiculos();
    }

    @PutMapping("/{vehiculoId}/asociar-municipio")
    @Operation(summary = "Asigna un vehículo al municipio del empleado autenticado")
    public void asociarMunicipio(@PathVariable Long vehiculoId,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        // Sección 9.1: el municipio lo certifica beusu, no lo envía el frontend
        this.service.asociarMunicipio(vehiculoId, usuario.municipio());
    }
}