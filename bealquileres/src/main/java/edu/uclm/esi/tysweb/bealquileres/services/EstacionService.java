package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.MunicipioInfoDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.NuevaEstacionRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.PuntoInteresDto;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/** Casos de uso Ubicar estación y Ubicar bicicletas. */
@Service
public class EstacionService {

    private final EstacionDao dao;
    private final MunicipioDao municipioDao;
    private final FeatureDao featureDao;
    private final VehiculoDao vehiculoDao;
    private final AlquilerDao alquilerDao;
    private final double bateriaMinima;

    public EstacionService(EstacionDao dao, MunicipioDao municipioDao, FeatureDao featureDao,
            VehiculoDao vehiculoDao, AlquilerDao alquilerDao,
            @org.springframework.beans.factory.annotation.Value("${app.bateria-minima-alquiler:20}") double bateriaMinima) {
        this.bateriaMinima = bateriaMinima;
        this.dao = dao;
        this.municipioDao = municipioDao;
        this.featureDao = featureDao;
        this.vehiculoDao = vehiculoDao;
        this.alquilerDao = alquilerDao;
    }

    public MunicipioInfoDto info(String municipio, Double latUsuario, Double lonUsuario) {
        Municipio m = municipioDao.findByName(municipio);
        if (m == null)
            return new MunicipioInfoDto(municipio, false, 0, latUsuario, lonUsuario);
        return new MunicipioInfoDto(municipio, true, featureDao.countByMunicipio(municipio),
                m.getLatitude(), m.getLongitude());
    }

    /** RN-MUN-01: los puntos de interés deben estar cargados. 409 si no. */
    Municipio municipioCargado(String municipio) {
        Municipio m = municipioDao.findByName(municipio);
        if (m == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Primero hay que cargar los puntos de interés del municipio");
        return m;
    }

    public List<PuntoInteresDto> puntos(String municipio, String q, int limite) {
        municipioCargado(municipio);
        Set<String> ocupados = new HashSet<>();
        dao.findByMunicipio(municipio).forEach(e -> ocupados.add(e.getFeatureId()));
        return featureDao.buscar(municipio, q == null ? "" : q.trim(), PageRequest.of(0, Math.min(Math.max(limite, 1), 200)))
                .stream()
                .map(f -> new PuntoInteresDto(f.getId(), nombre(f), f.getLatitude(), f.getLongitude(),
                        ocupados.contains(f.getId())))
                .toList();
    }

    private static String nombre(Feature f) {
        String n = f.getName() == null ? "Punto sin nombre" : f.getName();
        return f.getNumber() == null || f.getNumber().isBlank() ? n : n + ", " + f.getNumber();
    }

    public List<EstacionDto> listar(String municipio) {
        return dao.findByMunicipio(municipio).stream().map(e -> dto(e, null)).toList();
    }

    public EstacionDto dto(Estacion e, Double distancia) {
        long aparcadas = vehiculoDao.countEnEstacion(e.getId());
        long enCamino = alquilerDao.countEnCaminoA(e.getId());
        // Solo cuentan las que de verdad se pueden alquilar (RN-ALQ-04)
        long disponibles = vehiculoDao.findDisponibles(e.getId()).stream()
                .filter(v -> v.getBateria() == null || v.getBateria() >= bateriaMinima).count();
        return new EstacionDto(e.getId(), e.getNombre(), e.getMunicipio().getName(), e.getLatitud(),
                e.getLongitud(), e.getCapacidad(), aparcadas, enCamino, disponibles, distancia);
    }

    /** Huecos ocupados: bicis aparcadas + bicis en ruta hacia ella (ya tienen hueco reservado). */
    long ocupacion(Estacion e) {
        return vehiculoDao.countEnEstacion(e.getId()) + alquilerDao.countEnCaminoA(e.getId());
    }

    /** Ubicar estación (RN-MUN-01, RN-EST-01, RN-EST-02). */
    @Transactional
    public EstacionDto crear(String municipio, NuevaEstacionRequest req) {
        Municipio m = municipioCargado(municipio);
        if (req.capacidad() == null || req.capacidad() < 1 || req.capacidad() > 100)
            throw new IllegalArgumentException("La capacidad debe estar entre 1 y 100 bicicletas");
        Feature f = featureDao.findById(req.featureId() == null ? "" : req.featureId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El punto de interés no existe"));
        // RN-EST-01: el punto debe ser del municipio del empleado (9.1: el municipio lo da beusu)
        if (!f.getMunicipio().getId().equals(m.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El punto de interés no pertenece a tu municipio");
        if (dao.existsByFeatureId(f.getId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una estación en ese punto");
        Estacion e = new Estacion();
        e.setMunicipio(m);
        e.setFeatureId(f.getId());
        e.setNombre(req.nombre() != null && !req.nombre().isBlank() ? req.nombre().trim() : nombre(f));
        e.setLatitud(f.getLatitude());
        e.setLongitud(f.getLongitude());
        e.setCapacidad(req.capacidad());
        try {
            return dto(dao.saveAndFlush(e), null);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya hay una estación en ese punto");
        }
    }

    /**
     * Ubicar bicicletas (RN-EST-02, RN-EST-03, RC-CON-02). La estación se bloquea
     * (SELECT ... FOR UPDATE) mientras se cuenta y se ocupa su capacidad.
     */
    @Transactional
    public EstacionDto ubicar(String municipio, Long estacionId, List<Long> vehiculoIds) {
        if (vehiculoIds == null || vehiculoIds.isEmpty())
            throw new IllegalArgumentException("Selecciona al menos una bicicleta");
        Estacion e = dao.findByIdParaActualizar(estacionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La estación no existe"));
        if (!e.getMunicipio().getName().equals(municipio))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La estación no es de tu municipio");

        List<Vehiculo> vehiculos = vehiculoDao.findAllById(new HashSet<>(vehiculoIds));
        if (vehiculos.size() != new HashSet<>(vehiculoIds).size())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Alguna bicicleta no existe");
        long nuevas = 0;
        for (Vehiculo v : vehiculos) {
            if (v.getMunicipio() == null || !v.getMunicipio().getName().equals(municipio))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "La bicicleta " + v.getMatricula() + " no pertenece a tu municipio");
            if (!v.isAsignadaDefinitiva())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La bicicleta " + v.getMatricula() + " está preasignada: falta confirmar el pago");
            if (v.isAlquilada())
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La bicicleta " + v.getMatricula() + " está alquilada ahora mismo");
            if (v.getEstacion() == null || !v.getEstacion().getId().equals(e.getId()))
                nuevas++;
        }
        long ocupadas = ocupacion(e);
        if (ocupadas + nuevas > e.getCapacidad())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La estación solo tiene " + (e.getCapacidad() - ocupadas) + " huecos libres");
        for (Vehiculo v : vehiculos) {
            v.setEstacion(e);
            v.setLatitud(e.getLatitud());
            v.setLongitud(e.getLongitud());
        }
        vehiculoDao.saveAllAndFlush(vehiculos);
        return dto(e, null);
    }
}
