package edu.uclm.esi.tysweb.bealquileres.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import edu.uclm.esi.tysweb.bealquileres.audit.RequestLogInterceptor;
import edu.uclm.esi.tysweb.bealquileres.auth.AuthInterceptor;

/**
 * Interceptores:
 * 1. RequestLogInterceptor (RT-LOG-01) sobre TODAS las peticiones. Va primero
 *    para que también queden registradas las rechazadas por autenticación.
 * 2. AuthInterceptor (RT-AUT-02) sobre los casos de uso protegidos.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final RequestLogInterceptor requestLogInterceptor;

    public WebConfig(AuthInterceptor authInterceptor, RequestLogInterceptor requestLogInterceptor) {
        this.authInterceptor = authInterceptor;
        this.requestLogInterceptor = requestLogInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestLogInterceptor)
                .addPathPatterns("/**")
                .order(0);
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/vehiculos/**", "/api/municipios/**")
                .order(1);
    }
}
