package edu.uclm.esi.tysweb.bealquileres.ws;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.services.EstacionService;
import edu.uclm.esi.tysweb.bealquileres.simulador.SimuladorClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Consultar mapa (RT-LOC-02): bealquileres empuja por WebSocket, cada 2 s, el
 * estado del municipio del empleado: estaciones, bicis aparcadas y bicis en
 * circulación (estas últimas las pide al simulador por HTTP). Si el simulador no
 * responde, se sigue enviando lo demás con simuladorDisponible=false (RC-DISP-01).
 */
@Component
public class MapaWebSocketHandler extends TextWebSocketHandler {

    private final Map<String, Set<WebSocketSession>> sesiones = new ConcurrentHashMap<>();
    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;
    private final MunicipioDao municipioDao;
    private final EstacionService estacionService;
    private final SimuladorClient simulador;
    private final TransactionTemplate tx;
    private final JsonMapper json = JsonMapper.builder().findAndAddModules().build();

    public MapaWebSocketHandler(EstacionDao estacionDao, VehiculoDao vehiculoDao, MunicipioDao municipioDao,
            EstacionService estacionService, SimuladorClient simulador, TransactionTemplate tx) {
        this.tx = tx;
        this.estacionDao = estacionDao;
        this.vehiculoDao = vehiculoDao;
        this.municipioDao = municipioDao;
        this.estacionService = estacionService;
        this.simulador = simulador;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String municipio = (String) session.getAttributes().get(MapaHandshakeInterceptor.MUNICIPIO);
        WebSocketSession segura = new ConcurrentWebSocketSessionDecorator(session, 5_000, 512 * 1024);
        sesiones.computeIfAbsent(municipio, k -> ConcurrentHashMap.newKeySet()).add(segura);
        enviar(segura, foto(municipio)); // primera foto inmediata, sin esperar al siguiente tick
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sesiones.values().forEach(set -> set.removeIf(s -> s.getId().equals(session.getId())));
    }

    @Scheduled(fixedDelay = 2_000)
    public void difundir() {
        sesiones.forEach((municipio, set) -> {
            set.removeIf(s -> !s.isOpen());
            if (set.isEmpty()) return;
            String foto = foto(municipio);
            set.forEach(s -> enviar(s, foto));
        });
    }

    /** Se llama desde la propia clase: la transacción se abre a mano (las relaciones son LAZY). */
    public String foto(String municipio) {
        // El simulador se consulta fuera de la transacción para no retener la conexión a BD
        List<Map<String, Object>> enCirculacion = simulador.vehiculosEnCirculacion(municipio);
        Map<String, Object> m = tx.execute(status -> datosDeBD(municipio));
        m.put("simuladorDisponible", enCirculacion != null);
        m.put("enCirculacion", enCirculacion == null ? List.of() : enCirculacion);
        return json.writeValueAsString(m);
    }

    private Map<String, Object> datosDeBD(String municipio) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("municipio", municipio);
        Municipio mun = municipioDao.findByName(municipio);
        m.put("cargado", mun != null);
        if (mun != null) {
            m.put("latitud", mun.getLatitude());
            m.put("longitud", mun.getLongitude());
        }
        m.put("estaciones", estacionDao.findByMunicipio(municipio).stream()
                .map(e -> estacionService.dto(e, null)).toList());
        m.put("aparcadas", vehiculoDao.findByMunicipio(municipio).stream()
                .filter(v -> v.getEstacion() != null)
                .map(VehiculoDto::of).toList());
        return m;
    }

    private static void enviar(WebSocketSession s, String texto) {
        try {
            if (s.isOpen()) s.sendMessage(new TextMessage(texto));
        } catch (IOException | IllegalStateException e) {
            // Sesión rota: se limpia en la siguiente difusión
        }
    }
}
