package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dto.FeatureDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service
public class MunicipioService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MunicipioService.class);
    private static final int BATCH_SIZE = 500;

    private final CartoCiudadClient cartoCiudadClient;
    private final MunicipioDao dao;
    private final FeatureDao featureDao;
    private final SseService sseService;
    private final TransactionTemplate tx;
    private final int maxFeatures;

    public MunicipioService(CartoCiudadClient cartoCiudadClient, MunicipioDao dao, FeatureDao featureDao,
            SseService sseService, TransactionTemplate tx,
            @Value("${idee.max-features:5000}") int maxFeatures) {
        this.cartoCiudadClient = cartoCiudadClient;
        this.dao = dao;
        this.featureDao = featureDao;
        this.sseService = sseService;
        this.tx = tx;
        this.maxFeatures = maxFeatures;
    }

    /**
     * Caso de uso "Especificar municipio" (RN-MUN-01).
     *
     * - El municipio y sus coordenadas los certifica beusu (sección 9.1), nunca el frontend.
     * - Si ya está cargado: 409 (escenario alternativo 2).
     * - Primero se descarga TODO de idee.es y solo después se escribe en BD, en una
     *   única transacción: si idee.es falla no queda un municipio a medio cargar (RC-REL-01).
     */
    public int load(UsuarioSesionDto usuario, Integer offset, Integer limit, Boolean progress) {
        String name = usuario.municipio();
        if (name == null || name.isBlank())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario no tiene municipio asociado");
        if (this.dao.findByName(name) != null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El municipio " + name + " ya está cargado");

        int desde = offset == null || offset < 0 ? 0 : offset;
        int cuantos = limit == null || limit <= 0
                ? Math.min(cartoCiudadClient.getNumeroDeDirecciones(name), maxFeatures)
                : Math.min(limit, maxFeatures);
        List<FeatureDto> features = cartoCiudadClient.load(name, desde, cuantos);
        if (features.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "idee.es no devuelve puntos de interés para " + name);

        boolean notificar = Boolean.TRUE.equals(progress); // progress es opcional: evitar NPE al desempaquetar
        try {
            Integer processed = tx.execute(status -> persist(name, usuario, features, notificar));
            if (notificar)
                this.sseService.send(name, "completed", processed);
            LOGGER.info("Municipio {} cargado con {} puntos de interés", name, processed);
            return processed == null ? 0 : processed;
        } catch (DataIntegrityViolationException e) {
            // Dos cargas simultáneas del mismo municipio: la restricción UNIQUE(name) deja pasar solo una
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El municipio " + name + " ya está cargado");
        }
    }

    private int persist(String name, UsuarioSesionDto usuario, List<FeatureDto> features, boolean notificar) {
        Municipio municipio = new Municipio();
        municipio.setName(name);
        municipio.setLatitude(usuario.latitud());
        municipio.setLongitude(usuario.longitud());
        this.dao.saveAndFlush(municipio);

        int processed = 0;
        List<Feature> batch = new ArrayList<>(BATCH_SIZE);
        for (FeatureDto dto : features) {
            if (dto.geometry() == null || dto.geometry().coordinates() == null
                    || dto.geometry().coordinates().size() < 2)
                continue;
            Feature feature = new Feature();
            feature.setIdeeId(dto.id());
            // GeoJSON guarda las coordenadas como [longitud, latitud]
            feature.setLongitude(dto.geometry().coordinates().get(0));
            feature.setLatitude(dto.geometry().coordinates().get(1));
            feature.setMunicipio(municipio);
            if (dto.properties() != null) {
                feature.setName(dto.properties().componentThoroughfareName());
                feature.setNumber(dto.properties().locatorDesignatorAddressNumber());
                feature.setZipCode(dto.properties().componenPostalDescriptor());
            }
            batch.add(feature);
            processed++;
            if (batch.size() == BATCH_SIZE) {
                this.featureDao.saveAllAndFlush(batch);
                batch.clear();
                if (notificar)
                    this.sseService.send(name, "progress", processed);
            }
        }
        if (!batch.isEmpty())
            this.featureDao.saveAllAndFlush(batch);
        return processed;
    }

    public Integer getNumeroDeDirecciones(String municipio) {
        return this.cartoCiudadClient.getNumeroDeDirecciones(municipio);
    }

    public List<Municipio> findAll() {
        return this.dao.findAll();
    }

    public Municipio findByName(String name) {
        return this.dao.findByName(name);
    }
}
