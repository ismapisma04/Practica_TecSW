package edu.uclm.esi.tysweb.bealquileres.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.model.Compra;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * RN-COM-02 / RC-CON-03: la preasignación caduca a los 30 minutos. Se prueba con un
 * Clock adelantado, sin esperar el tiempo real.
 */
class CompraServiceCaducidadTest {

    private CompraDao dao;
    private VehiculoDao vehiculoDao;
    private CompraService service;
    private Compra compra;
    private Vehiculo bici;

    @BeforeEach
    void setUp() {
        dao = mock(CompraDao.class);
        vehiculoDao = mock(VehiculoDao.class);
        service = new CompraService(dao, vehiculoDao, mock(EstacionService.class), 1200, 30);
        compra = new Compra();
        compra.setMunicipio("Almagro");
        compra.setCantidad(1);
        compra.setExpira(Instant.now().plus(Duration.ofMinutes(30)));
        bici = new Vehiculo();
        bici.setPreasignadoHasta(compra.getExpira());
        when(dao.findById(compra.getId())).thenReturn(Optional.of(compra));
        when(dao.save(any(Compra.class))).thenAnswer(i -> i.getArgument(0));
        when(vehiculoDao.findByCompraId(compra.getId())).thenReturn(List.of(bici));
    }

    private void adelantar(Duration d) {
        service.setClock(Clock.offset(Clock.systemDefaultZone(), d));
    }

    @Test
    void confirmarConLaPreasignacionCaducadaDa409() {
        adelantar(Duration.ofMinutes(31));
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.confirmar(compra.getId()));
        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        assertEquals(Compra.PREASIGNADA, compra.getEstado());
    }

    @Test
    void confirmarDentroDePlazoAsignaDefinitivamente() {
        adelantar(Duration.ofMinutes(29));
        service.confirmar(compra.getId());
        assertEquals(Compra.CONFIRMADA, compra.getEstado());
        assertNull(bici.getPreasignadoHasta());
    }

    @Test
    void renovarAlEmpezarElPagoAlargaLaPreasignacion() {
        adelantar(Duration.ofMinutes(20));
        Instant antes = compra.getExpira();
        service.renovar(compra.getId());
        assertTrue(compra.getExpira().isAfter(antes));
        assertEquals(compra.getExpira(), bici.getPreasignadoHasta());
    }

    @Test
    void renovarUnaPreasignacionCaducadaDa409() {
        adelantar(Duration.ofMinutes(31));
        assertThrows(ResponseStatusException.class, () -> service.renovar(compra.getId()));
    }
}
