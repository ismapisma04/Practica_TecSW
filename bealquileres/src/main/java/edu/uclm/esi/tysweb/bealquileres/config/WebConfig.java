package edu.uclm.esi.tysweb.bealquileres.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import edu.uclm.esi.tysweb.bealquileres.audit.RequestLogInterceptor;
import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;
import edu.uclm.esi.tysweb.bealquileres.auth.InternalKeyInterceptor;

/**
 * Interceptores:
 * 1. RequestLogInterceptor (RT-LOG-01) sobre TODAS las peticiones. Va primero
 *    para que también queden registradas las rechazadas por autenticación.
 * 2. AuthInterceptor (RT-AUT-02) sobre los casos de uso protegidos.
 * 3. InternalKeyInterceptor sobre /api/internal/** (beusu y simulador).
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final RequestLogInterceptor requestLogInterceptor;
    private final InternalKeyInterceptor internalKeyInterceptor;

    public WebConfig(AuthInterceptor authInterceptor, RequestLogInterceptor requestLogInterceptor,
            InternalKeyInterceptor internalKeyInterceptor) {
        this.authInterceptor = authInterceptor;
        this.requestLogInterceptor = requestLogInterceptor;
        this.internalKeyInterceptor = internalKeyInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestLogInterceptor)
                .addPathPatterns("/**")
                .order(0);
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/vehiculos/**", "/api/municipios/**", "/api/estaciones/**",
                        "/api/ciudadano/**")
                .excludePathPatterns("/api/vehiculos/precio")
                .order(1);
        // Llamadas entre backends: clave compartida, no token de usuario
        registry.addInterceptor(internalKeyInterceptor)
                .addPathPatterns("/api/internal/**")
                .order(1);
    }
}
