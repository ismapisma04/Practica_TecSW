package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.uclm.esi.tysweb.bealquileres.auth.BeusuClient;
import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;

/**
 * Tareas periódicas: caducidad de preasignaciones (RN-COM-02), recarga de baterías
 * (RN-BIC-03) y alquileres que superan la duración máxima (RN-ALQ-06).
 *
 * Caducidad: además de esta tarea, la preasignación se evalúa en el momento al
 * prerreservar y al confirmar (expira < ahora), así que entre dos pasadas no hay
 * ventana en la que se confirme una preasignación caducada.
 */
@Service
public class MantenimientoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(MantenimientoService.class);

    private final VehiculoDao vehiculoDao;
    private final CompraDao compraDao;
    private final AlquilerDao alquilerDao;
    private final BeusuClient beusu;
    private final Clock clock;
    private final double incrementoPorMinuto;
    private final Duration duracionMaxima;

    public MantenimientoService(VehiculoDao vehiculoDao, CompraDao compraDao, AlquilerDao alquilerDao,
            BeusuClient beusu, Clock clock,
            @Value("${app.horas-carga-completa:4}") double horasCarga,
            @Value("${app.alquiler-max-minutos:120}") long maxMinutos) {
        this.vehiculoDao = vehiculoDao;
        this.compraDao = compraDao;
        this.alquilerDao = alquilerDao;
        this.beusu = beusu;
        this.clock = clock;
        this.incrementoPorMinuto = 100.0 / (horasCarga * 60);
        this.duracionMaxima = Duration.ofMinutes(maxMinutos);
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
        Instant ahora = Instant.now(clock);
        int compras = compraDao.caducar(ahora);
        int bicis = vehiculoDao.liberarPreasignacionesCaducadas(ahora);
        if (compras + bicis > 0)
            LOGGER.info("Preasignaciones caducadas: {} compras, {} bicicletas liberadas", compras, bicis);
    }

    /** Una batería vacía tarda {horas} en llenarse: se suma la parte proporcional cada minuto. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void recargarBaterias() {
        vehiculoDao.recargar(incrementoPorMinuto);
    }

    /**
     * RN-ALQ-06: un alquiler que dura más de app.alquiler-max-minutos pasa a EXCEDIDO y se
     * avisa al ciudadano por correo (lo envía beusu, que tiene el servicio de correo). Si
     * beusu no responde, el alquiler queda EXCEDIDO sin aviso y se reintenta en la
     * siguiente pasada (RC-DISP-01); la tarea no falla por ello.
     */
    @Scheduled(fixedDelay = 60_000, initialDelay = 45_000)
    public void revisarAlquileresExcedidos() {
        Instant ahora = Instant.now(clock);
        int marcados = alquilerDao.marcarExcedidos(ahora.minus(duracionMaxima));
        if (marcados > 0) LOGGER.info("{} alquileres han pasado a EXCEDIDO", marcados);
        for (Alquiler a : alquilerDao.excedidosSinAviso()) {
            long minutos = Duration.between(a.getInicio(), ahora).toMinutes();
            if (beusu.avisarAlquilerExcedido(a.getEmailCiudadano(), a.getVehiculo().getMatricula(), minutos))
                alquilerDao.marcarAvisado(a.getId(), ahora);
            else
                LOGGER.warn("No se ha podido avisar del alquiler excedido {}: se reintentará", a.getId());
        }
    }
}
