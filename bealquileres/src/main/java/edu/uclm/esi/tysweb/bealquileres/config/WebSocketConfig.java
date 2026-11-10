package edu.uclm.esi.tysweb.bealquileres.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import edu.uclm.esi.tysweb.bealquileres.ws.MapaHandshakeInterceptor;
import edu.uclm.esi.tysweb.bealquileres.ws.MapaWebSocketHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MapaWebSocketHandler handler;
    private final MapaHandshakeInterceptor interceptor;
    private final String[] origenes;

    public WebSocketConfig(MapaWebSocketHandler handler, MapaHandshakeInterceptor interceptor,
            @Value("${app.cors.origins:http://localhost:4200}") String[] origenes) {
        this.handler = handler;
        this.interceptor = interceptor;
        this.origenes = origenes;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws/mapa")
                .addInterceptors(interceptor)
                .setAllowedOrigins(origenes);
    }
}
