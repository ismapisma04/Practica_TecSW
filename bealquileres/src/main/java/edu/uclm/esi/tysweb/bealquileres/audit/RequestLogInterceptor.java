package edu.uclm.esi.tysweb.bealquileres.audit;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import edu.uclm.esi.tysweb.bealquileres.dao.PeticionLogDao;
import edu.uclm.esi.tysweb.bealquileres.model.PeticionLog;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Interceptor de registro histórico de peticiones (RT-LOG-01, RC-AUD-01/02).
 *
 * Guarda instante, método, recurso (solo la ruta), código HTTP y resultado.
 * Se registra el primero de la cadena, así también quedan registradas las
 * peticiones rechazadas por autenticación. Si el registro falla, la petición
 * NO falla: la auditoría no debe tumbar el servicio.
 */
@Component
public class RequestLogInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLogInterceptor.class);
    private static final String INICIO = RequestLogInterceptor.class.getName() + ".inicio";

    private final PeticionLogDao dao;

    public RequestLogInterceptor(PeticionLogDao dao) {
        this.dao = dao;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(INICIO, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()))
            return; // preflight CORS: no aporta nada al histórico
        try {
            Object inicio = request.getAttribute(INICIO);
            long duracion = inicio instanceof Long l ? System.currentTimeMillis() - l : 0;
            int estado = ex != null && response.getStatus() < 400 ? 500 : response.getStatus();
            // getRequestURI() no incluye la query string, donde puede ir ?sessionToken= o ?token= (RC-SEC-05)
            dao.save(new PeticionLog(Instant.now(), request.getMethod(), request.getRequestURI(),
                    estado, duracion, request.getRemoteAddr()));
        } catch (RuntimeException e) {
            LOGGER.warn("No se ha podido registrar la petición {} {}: {}",
                    request.getMethod(), request.getRequestURI(), e.getMessage());
        }
    }
}
