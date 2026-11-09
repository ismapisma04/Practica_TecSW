package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.services.MunicipioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/municipios")
@Tag(
    name = "Municipios",
    description = "Operaciones relacionadas con la gestión de municipios por parte de los ayuntamientos"
)
public class MunicipioController {

    private final MunicipioService municipioService;

    public MunicipioController(MunicipioService municipioService) {
        this.municipioService = municipioService;
    }

    @GetMapping("/getNumeroDeDirecciones")
    @Operation(summary = "Devuelve el número de direcciones del municipio del empleado autenticado")
    public Integer getNumeroDeCalles(@RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        return this.municipioService.getNumeroDeDirecciones(usuario.municipio());
    }

    /**
     * Caso de uso "Especificar municipio". El municipio NO se recibe del cliente:
     * se toma del usuario certificado por beusu (sección 9.1).
     */
    @PostMapping("/load")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Carga en la base de datos los puntos de interés del municipio del empleado")
    public Map<String, Object> load(
            @RequestParam(required = false) @Parameter(description = "Índice de la dirección inicial (0 por defecto)") Integer offset,
            @RequestParam(required = false) @Parameter(description = "Número de direcciones a cargar (todas por defecto, con tope configurable)") Integer limit,
            @RequestParam(required = false) @Parameter(description = "Notificar progreso por SSE") Boolean progress,
            @RequestAttribute(AuthInterceptor.USUARIO) UsuarioSesionDto usuario) {
        int cargados = municipioService.load(usuario, offset, limit, progress);
        return Map.of("municipio", usuario.municipio(), "puntosDeInteres", cargados);
    }

    @GetMapping
    @Operation(summary = "Devuelve los municipios cargados")
    public List<Municipio> getTodosMunicipios() {
        return this.municipioService.findAll();
    }
}
