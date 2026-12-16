package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.EstacionesMunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.RutaAPieDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import edu.uclm.esi.tysweb.bealquileres.simulador.SimuladorClient;
import edu.uclm.esi.tysweb.bealquileres.simulador.SimuladorClient.Punto;
import edu.uclm.esi.tysweb.bealquileres.simulador.SimuladorClient.RutaRequest;

/** Casos de uso Alquilar (ciudadano) y Dejar (disparado por el simulador). */
@Service
public class AlquilerService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AlquilerService.class);

    private final AlquilerDao dao;
    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;
    private final EstacionService estacionService;
    private final SimuladorClient simulador;
    private final RutaAPieClient rutas;
    /** RN-ALQ-04: batería mínima (%) para poder alquilar, configurable */
    private final double bateriaMinima;
    /** RN-BIC-01: km que recorre una bici con el 100 % */
    private final double autonomiaKm;
    /** RN-ALQ-05: la ruta por calles es más larga que la línea recta; margen aplicado */
    private final double factorRuta;

    public AlquilerService(AlquilerDao dao, EstacionDao estacionDao, VehiculoDao vehiculoDao,
            EstacionService estacionService, SimuladorClient simulador, RutaAPieClient rutas,
            @Value("${app.bateria-minima-alquiler:20}") double bateriaMinima,
            @Value("${app.autonomia-km:50}") double autonomiaKm,
            @Value("${app.factor-ruta:1.4}") double factorRuta) {
        this.bateriaMinima = bateriaMinima;
        this.autonomiaKm = autonomiaKm;
        this.factorRuta = factorRuta;
        this.dao = dao;
        this.estacionDao = estacionDao;
        this.vehiculoDao = vehiculoDao;
        this.estacionService = estacionService;
        this.simulador = simulador;
        this.rutas = rutas;
    }

    /** Paso 2: estaciones más cercanas a la posición del ciudadano (de cualquier municipio, RN-CIU-01). */
    public List<EstacionDto> cercanas(double lat, double lon, int max) {
        return estacionDao.findAll().stream()
                .filter(e -> e.getLatitud() != null && e.getLongitud() != null)
                .map(e -> estacionService.dto(e, Geo.metros(lat, lon, e.getLatitud(), e.getLongitud())))
                .sorted(Comparator.comparingDouble(EstacionDto::distanciaMetros))
                .limit(Math.max(1, Math.min(max, 50)))
                .toList();
    }

    /**
     * Punto extra 1: estaciones del municipio en el que está el ciudadano. El
     * municipio es el de la estación más cercana a su posición (real o de prueba),
     * porque el ciudadano no tiene municipio asociado (RN-CIU-01).
     */
    public EstacionesMunicipioDto estacionesDelMunicipio(double lat, double lon) {
        List<EstacionDto> cercanas = cercanas(lat, lon, 1);
        if (cercanas.isEmpty())
            return new EstacionesMunicipioDto(null, List.of());
        String municipio = cercanas.get(0).municipio();
        List<EstacionDto> estaciones = estacionDao.findByMunicipio(municipio).stream()
                .filter(e -> e.getLatitud() != null && e.getLongitud() != null)
                .map(e -> estacionService.dto(e, Geo.metros(lat, lon, e.getLatitud(), e.getLongitud())))
                .sorted(Comparator.comparingDouble(EstacionDto::distanciaMetros))
                .toList();
        return new EstacionesMunicipioDto(municipio, estaciones);
    }

    /**
     * Punto extra 2: ruta caminando desde la posición del ciudadano hasta una estación.
     * Las coordenadas de la estación salen de la BD, no del front.
     */
    public RutaAPieDto rutaAPie(Long estacionId, double lat, double lon) {
        Estacion e = estacionDao.findById(estacionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La estación no existe"));
        return rutas.ruta(lat, lon, e.getLatitud(), e.getLongitud());
    }

    /**
     * Paso 3: bicis disponibles (activas, con su batería) en la estación. Las que no
     * llegan a la batería mínima se devuelven con alquilable=false para que feus las
     * muestre deshabilitadas (RN-ALQ-04).
     */
    public List<VehiculoDto> disponibles(Long estacionId) {
        if (!estacionDao.existsById(estacionId))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La estación no existe");
        return vehiculoDao.findDisponibles(estacionId).stream()
                .map(v -> VehiculoDto.of(v, bateriaSuficiente(v)))
                .toList();
    }

    private boolean bateriaSuficiente(Vehiculo v) {
        return v.getBateria() == null || v.getBateria() >= bateriaMinima;
    }

    /** Destinos posibles: estaciones del mismo municipio con algún hueco libre. */
    public List<EstacionDto> destinos(Long origenId) {
        Estacion origen = estacionDao.findById(origenId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La estación no existe"));
        return estacionDao.findByMunicipio(origen.getMunicipio().getName()).stream()
                .filter(e -> !e.getId().equals(origenId))
                .filter(e -> estacionService.ocupacion(e) < e.getCapacidad())
                .map(e -> estacionService.dto(e, Geo.metros(origen.getLatitud(), origen.getLongitud(),
                        e.getLatitud(), e.getLongitud())))
                .toList();
    }

    /**
     * Alquilar (RN-ALQ-01, RN-ALQ-02, RN-ALQ-04, RN-ALQ-05, RN-BIC-04, RC-CON-01). Todo
     * en una transacción: si el simulador no puede iniciar el trayecto, no queda nada a
     * medias (RC-REL-01).
     */
    @Transactional
    public AlquilerDto alquilar(UsuarioSesionDto u, Long vehiculoId, Long destinoId) {
        if (!u.cuotaPagada())
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Debes pagar la cuota de alta de 100 euros antes de alquilar");
        if (dao.existsByAbiertoPor(u.email()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tienes una bicicleta sin devolver: termina ese trayecto primero");

        Vehiculo v = vehiculoDao.findById(vehiculoId == null ? -1 : vehiculoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La bicicleta no existe"));
        Estacion origen = v.getEstacion();
        if (origen == null || v.isAlquilada() || !Boolean.TRUE.equals(v.getActivo()) || !v.isAsignadaDefinitiva())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La bicicleta no está disponible");
        // RN-ALQ-04: no se alquila una bici con menos batería que el mínimo configurado
        if (!bateriaSuficiente(v))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La bicicleta tiene menos del "
                    + Math.round(bateriaMinima) + " % de batería y no se puede alquilar");
        if (destinoId == null)
            throw new IllegalArgumentException("Falta la estación de destino");
        if (destinoId.equals(origen.getId()))
            throw new IllegalArgumentException("El destino debe ser distinto de la estación de origen");

        /*
         * Se bloquean (SELECT ... FOR UPDATE) origen y destino, SIEMPRE en orden de id.
         * - El destino, para que nadie ocupe a la vez su último hueco (RC-CON-02).
         * - El origen, porque el INSERT del alquiler comprueba su clave foránea y MySQL
         *   pide un bloqueo sobre esa fila. Sin el orden fijo, un alquiler A->B y otro
         *   B->A simultáneos se esperaban mutuamente (interbloqueo detectado con JMeter).
         */
        Long primero = Math.min(origen.getId(), destinoId);
        Long segundo = Math.max(origen.getId(), destinoId);
        Estacion e1 = estacionDao.findByIdParaActualizar(primero).orElse(null);
        Estacion e2 = estacionDao.findByIdParaActualizar(segundo).orElse(null);
        Estacion destino = destinoId.equals(primero) ? e1 : e2;
        if (destino == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La estación de destino no existe");
        if (!destino.getMunicipio().getId().equals(origen.getMunicipio().getId()))
            throw new IllegalArgumentException("El destino debe estar en el mismo municipio");
        if (estacionService.ocupacion(destino) >= destino.getCapacidad())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La estación de destino está llena");
        // RN-ALQ-05: la batería debe alcanzar para llegar al destino (estimación: línea
        // recta por un factor de rodeo; 1 % de batería = autonomiaKm/100 km, RN-BIC-01)
        double kmEstimados = Geo.metros(origen.getLatitud(), origen.getLongitud(),
                destino.getLatitud(), destino.getLongitud()) / 1000.0 * factorRuta;
        double kmDisponibles = (v.getBateria() == null ? 100 : v.getBateria()) / 100.0 * autonomiaKm;
        if (kmEstimados > kmDisponibles)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La batería de la bicicleta no alcanza para llegar a esa estación de destino");

        // Datos que se necesitan después: el UPDATE siguiente limpia el contexto de persistencia
        String municipio = origen.getMunicipio().getName();
        Punto puntoOrigen = new Punto(origen.getLatitud(), origen.getLongitud(), origen.getNombre());
        Punto puntoDestino = new Punto(destino.getLatitud(), destino.getLongitud(), destino.getNombre());
        double bateria = v.getBateria() == null ? 100 : v.getBateria();
        Long origenId = origen.getId();

        // RC-CON-01: solo uno de dos alquileres simultáneos de la misma bici obtiene 1
        if (vehiculoDao.retirarParaAlquiler(v.getId(), origenId, bateriaMinima) != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Otra persona acaba de alquilar esta bicicleta");

        Alquiler a = new Alquiler();
        a.setEmailCiudadano(u.email());
        a.setVehiculo(vehiculoDao.getReferenceById(v.getId()));
        a.setOrigen(estacionDao.getReferenceById(origenId));
        a.setDestino(estacionDao.getReferenceById(destino.getId()));
        a.setBateriaInicial(bateria);
        try {
            a = dao.saveAndFlush(a);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tienes una bicicleta sin devolver: termina ese trayecto primero");
        }

        // Paso 8: el simulador pone la bici en marcha. Si falla, excepción -> rollback
        simulador.iniciarRuta(new RutaRequest(a.getId(), v.getId(), municipio, puntoOrigen, puntoDestino, bateria));
        LOGGER.info("Alquiler {} iniciado: bici {} de {} a {}", a.getId(), v.getId(), puntoOrigen.nombre(), puntoDestino.nombre());
        return dto(dao.findById(a.getId()).orElseThrow());
    }

    public AlquilerDto actual(String email) {
        return dao.findFirstByEmailCiudadanoOrderByInicioDesc(email).map(AlquilerService::dto).orElse(null);
    }

    /**
     * Dejar (RN-ALQ-03): lo llama el simulador al llegar a la estación de destino.
     * Idempotente: si el simulador reintenta, no se procesa dos veces. Cierra tanto
     * alquileres EN_CURSO como EXCEDIDOS. Si mientras tanto un empleado marcó la bici
     * como no activa, la devolución se registra igual (el ciudadano no queda bloqueado
     * por RN-ALQ-02) y la bici queda en la estación sin ofrecerse (RN-BIC-04).
     */
    @Transactional
    public AlquilerDto dejar(Long alquilerId, Double distanciaMetros, Double bateria) {
        Alquiler a = dao.findById(alquilerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El alquiler no existe"));
        if (Alquiler.DEVUELTO.equals(a.getEstado()))
            return dto(a);
        double metros = distanciaMetros == null ? 0 : Math.max(0, distanciaMetros);
        double bat = bateria == null ? a.getBateriaInicial() : Math.max(0, Math.min(100, bateria));
        Vehiculo v = vehiculoDao.findById(a.getVehiculo().getId()).orElseThrow();
        Estacion destino = a.getDestino();
        v.setEstacion(destino);
        v.setLatitud(destino.getLatitud());
        v.setLongitud(destino.getLongitud());
        v.setBateria(bat);
        v.setDistanciaTotal((v.getDistanciaTotal() == null ? 0 : v.getDistanciaTotal()) + metros / 1000.0);
        v.setAlquilada(false);
        vehiculoDao.save(v);
        a.devolver(metros, bat);
        LOGGER.info("Alquiler {} devuelto en {} ({} m, batería {} %)", a.getId(), destino.getNombre(),
                Math.round(metros), Math.round(bat));
        return dto(dao.save(a));
    }

    static AlquilerDto dto(Alquiler a) {
        Vehiculo v = a.getVehiculo();
        return new AlquilerDto(a.getId(), a.getEstado(), v.getMatricula(), v.getId(),
                a.getOrigen() != null ? a.getOrigen().getNombre() : null,
                a.getDestino() != null ? a.getDestino().getNombre() : null,
                a.getDestino() != null ? a.getDestino().getLatitud() : null,
                a.getDestino() != null ? a.getDestino().getLongitud() : null,
                a.getInicio(), a.getFin(), a.getBateriaInicial(), a.getBateriaFinal(), a.getDistanciaMetros());
    }
}
