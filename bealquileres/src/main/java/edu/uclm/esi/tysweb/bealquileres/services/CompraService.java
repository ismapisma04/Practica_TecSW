package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.CompraDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.PrecioDto;
import edu.uclm.esi.tysweb.bealquileres.model.Compra;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * Comprar bicicletas (RN-COM-01..04, RC-CON-03). Mensajes 1.1 y 2.1 del anexo 11.3:
 * precio y preasignación. La confirmación (4.3.1.2) la pide beusu tras verificar el pago.
 */
@Service
public class CompraService {

    private final CompraDao dao;
    private final VehiculoDao vehiculoDao;
    private final EstacionService estacionService;
    private final long precioEuros;
    private final Duration preasignacion;
    private Clock clock = Clock.systemDefaultZone();

    @org.springframework.beans.factory.annotation.Autowired
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    private Instant ahora() {
        return Instant.now(clock);
    }

    /** La duración se lee de app.preasignacion-minutos: se cambia sin recompilar (RN-COM-02). */
    public CompraService(CompraDao dao, VehiculoDao vehiculoDao, EstacionService estacionService,
            @Value("${app.precio-bicicleta-euros:1200}") long precioEuros,
            @Value("${app.preasignacion-minutos:30}") long minutos) {
        this.dao = dao;
        this.vehiculoDao = vehiculoDao;
        this.estacionService = estacionService;
        this.precioEuros = precioEuros;
        this.preasignacion = Duration.ofMinutes(minutos);
    }

    public PrecioDto precio() {
        return new PrecioDto(precioEuros, (int) preasignacion.toMinutes(), vehiculoDao.countLibres());
    }

    @Transactional
    public CompraDto prerreservar(String municipio, String email, Integer cantidad) {
        if (cantidad == null || cantidad < 1 || cantidad > 50)
            throw new IllegalArgumentException("La cantidad debe estar entre 1 y 50 bicicletas");
        Municipio m = estacionService.municipioCargado(municipio);
        // Antes de buscar, se liberan las preasignaciones caducadas
        vehiculoDao.liberarPreasignacionesCaducadas(ahora());
        dao.caducar(ahora());

        // RN-COM-01 + RC-CON-03: libres y bloqueadas hasta el commit
        List<Vehiculo> libres = vehiculoDao.findLibresParaPreasignar(PageRequest.of(0, cantidad));
        if (libres.size() < cantidad)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No hay suficientes bicicletas sin asignar (quedan " + libres.size() + ")");

        Compra c = new Compra();
        c.setMunicipio(municipio);
        c.setEmailEmpleado(email);
        c.setCantidad(cantidad);
        c.setImporteCentimos(precioEuros * 100 * cantidad);
        c.setExpira(ahora().plus(preasignacion));
        dao.save(c);
        for (Vehiculo v : libres) {
            v.setMunicipio(m);
            v.setCompraId(c.getId());
            v.setPreasignadoHasta(c.getExpira());
        }
        vehiculoDao.saveAll(libres);
        return dto(c);
    }

    public CompraDto get(String id) {
        return dto(dao.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "La compra no existe")));
    }

    /**
     * Se llama al empezar el pago (prepay de beusu), ANTES de cobrar: comprueba que la
     * preasignación sigue vigente y la alarga otros N minutos desde ahora, para que el
     * empleado tenga el tiempo completo para pagar. 409 si ya había caducado.
     */
    @Transactional
    public CompraDto renovar(String id) {
        Compra c = dao.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "La compra no existe"));
        List<Vehiculo> vehiculos = vehiculoDao.findByCompraId(id);
        if (!Compra.PREASIGNADA.equals(c.getEstado()) || c.getExpira().isBefore(ahora())
                || vehiculos.size() != c.getCantidad())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La preasignación ha caducado");
        c.setExpira(ahora().plus(preasignacion));
        for (Vehiculo v : vehiculos)
            v.setPreasignadoHasta(c.getExpira());
        vehiculoDao.saveAll(vehiculos);
        return dto(dao.save(c));
    }

    /**
     * RN-COM-03: con el pago confirmado, la asignación pasa a ser definitiva.
     * 409 si la preasignación ya había caducado (beusu devuelve entonces el dinero).
     */
    @Transactional
    public CompraDto confirmar(String id) {
        Compra c = dao.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "La compra no existe"));
        if (Compra.CONFIRMADA.equals(c.getEstado()))
            return dto(c); // idempotente: beusu puede reintentar
        List<Vehiculo> vehiculos = vehiculoDao.findByCompraId(id);
        if (Compra.CADUCADA.equals(c.getEstado()) || c.getExpira().isBefore(ahora())
                || vehiculos.size() != c.getCantidad())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La preasignación ha caducado");
        for (Vehiculo v : vehiculos)
            v.setPreasignadoHasta(null);
        vehiculoDao.saveAll(vehiculos);
        c.setEstado(Compra.CONFIRMADA);
        c.setConfirmada(ahora());
        return dto(dao.save(c));
    }

    private static CompraDto dto(Compra c) {
        return new CompraDto(c.getId(), c.getMunicipio(), c.getCantidad(), c.getImporteCentimos(),
                c.getEstado(), c.getExpira());
    }
}
