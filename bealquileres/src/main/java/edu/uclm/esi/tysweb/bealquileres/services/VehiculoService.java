package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service 
public class VehiculoService {

    @Autowired 
    private VehiculoDao dao;

    public void createVehicles(Integer numberOfVehicles) {
        List<Vehiculo> vehiculos = new ArrayList<>();
        for (int i=0; i<numberOfVehicles; i++)
            vehiculos.add(new Vehiculo());
        this.dao.saveAll(vehiculos);
    }

    public List<VehiculoDto> getVehiculos() {
        return this.dao.findAll().stream()
            .map(v -> new VehiculoDto(v.getId(), v.getMatricula(),
                v.getLatitud(), v.getLongitud(), v.getDistanciaTotal(), v.getBateria(),
                v.getActivo(), v.getMunicipio()!=null ? v.getMunicipio().getName() : null
                )).toList();
    }

    @Autowired 
    private MunicipioDao municipioDao;

    @Transactional
    public void asociarMunicipio(Long vehiculoId, String municipioName) {
        Municipio municipio = this.municipioDao.findByName(municipioName);
        if (municipio==null) {
            // RN-MUN-01: los puntos de interés del municipio deben estar cargados
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "El municipio " + municipioName + " todavía no está cargado");
        }
        if (this.dao.asignarSiLibre(vehiculoId, municipio) == 1)
            return;
        // No se ha actualizado nada: o no existe o ya tenía municipio
        if (!this.dao.existsById(vehiculoId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehículo no encontrado");
        throw new ResponseStatusException(HttpStatus.CONFLICT,
            "El vehículo ya está asignado a un municipio");
    }

}
