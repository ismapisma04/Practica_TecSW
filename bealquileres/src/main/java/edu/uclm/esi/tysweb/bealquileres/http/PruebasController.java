package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import io.swagger.v3.oas.annotations.Hidden;

/**
 * Endpoints SOLO para las pruebas automáticas (sección 12.1): existen únicamente con el
 * perfil "test" (--spring.profiles.active=test). Permiten preparar precondiciones que
 * la API normal no ofrece, como una bici con poca batería, sin tocar la BD a mano.
 */
@Hidden
@Profile("test")
@RestController
@RequestMapping("/api/test")
public class PruebasController {

    public record BateriaRequest(Double bateria) { }

    private final VehiculoDao vehiculoDao;

    public PruebasController(VehiculoDao vehiculoDao) {
        this.vehiculoDao = vehiculoDao;
    }

    @PutMapping("/vehiculos/{id}/bateria")
    @Transactional
    public VehiculoDto bateria(@PathVariable Long id, @RequestBody BateriaRequest req) {
        if (req == null || req.bateria() == null || req.bateria() < 0 || req.bateria() > 100)
            throw new IllegalArgumentException("La batería debe estar entre 0 y 100");
        Vehiculo v = vehiculoDao.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La bicicleta no existe"));
        v.setBateria(req.bateria());
        return VehiculoDto.of(vehiculoDao.save(v));
    }
}
