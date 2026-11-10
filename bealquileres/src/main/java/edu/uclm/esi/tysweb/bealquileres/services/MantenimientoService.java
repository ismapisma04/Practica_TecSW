package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;

/** Tareas periódicas: caducidad de preasignaciones (RN-COM-02) y recarga de baterías (RN-BIC-03). */
@Service
public class MantenimientoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MantenimientoService.class);

    private final VehiculoDao vehiculoDao;
    private final CompraDao compraDao;
    private final double incrementoPorMinuto;

    public MantenimientoService(VehiculoDao vehiculoDao, CompraDao compraDao,
            @Value("${app.horas-carga-completa:4}") double horasCarga) {
        this.vehiculoDao = vehiculoDao;
        this.compraDao = compraDao;
        this.incrementoPorMinuto = 100.0 / (horasCarga * 60);
    }

    /** Al arrancar: datos anteriores a esta versión (columna alquilada a null). */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void normalizarDatos() {
        int n = vehiculoDao.normalizarAlquilada();
        if (n > 0) LOGGER.info("{} bicicletas antiguas normalizadas (alquilada = false)", n);
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 10_000)
    @Transactional
    public void caducarPreasignaciones() {
        int compras = compraDao.caducar(Instant.now());
        int bicis = vehiculoDao.liberarPreasignacionesCaducadas(Instant.now());
        if (compras + bicis > 0)
            LOGGER.info("Preasignaciones caducadas: {} compras, {} bicicletas liberadas", compras, bicis);
    }

    /** Una batería vacía tarda {horas} en llenarse: se suma la parte proporcional cada minuto. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void recargarBaterias() {
        vehiculoDao.recargar(incrementoPorMinuto);
    }
}
