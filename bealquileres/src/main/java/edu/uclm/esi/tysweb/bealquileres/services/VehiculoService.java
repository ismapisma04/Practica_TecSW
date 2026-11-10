package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstadoVehiculoRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

@Service
public class VehiculoService {

    private final VehiculoDao dao;

    public VehiculoService(VehiculoDao dao) {
        this.dao = dao;
    }

    public void createVehicles(Integer numberOfVehicles) {
        List<Vehiculo> vehiculos = new ArrayList<>();
        for (int i = 0; i < numberOfVehicles; i++)
            vehiculos.add(new Vehiculo());
        this.dao.saveAll(vehiculos);
    }

    public List<VehiculoDto> getVehiculos() {
        return this.dao.findAll().stream().map(VehiculoDto::of).toList();
    }

    /** Bicicletas de mi municipio (preasignadas incluidas, marcadas como tales). */
    public List<VehiculoDto> delMunicipio(String municipio) {
        return this.dao.findByMunicipio(municipio).stream().map(VehiculoDto::of).toList();
    }

    /**
     * Gestionar bicicleta (RN-BIC-04): estado activo/no activo y observación
     * (pinchada, robada...). Ortogonal a su ubicación física (sección 4.3).
     */
    @Transactional
    public VehiculoDto cambiarEstado(String municipio, Long id, EstadoVehiculoRequest req) {
        Vehiculo v = dao.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La bicicleta no existe"));
        if (v.getMunicipio() == null || !v.getMunicipio().getName().equals(municipio))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La bicicleta no pertenece a tu municipio");
        if (!v.isAsignadaDefinitiva())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La bicicleta está pendiente de pago");
        if (req.activo() != null)
            v.setActivo(req.activo());
        if (req.observacion() != null) {
            String obs = req.observacion().trim();
            if (obs.length() > 255)
                throw new IllegalArgumentException("La observación no puede superar 255 caracteres");
            v.setObservacion(obs.isEmpty() ? null : obs);
        }
        return VehiculoDto.of(dao.save(v));
    }
}
