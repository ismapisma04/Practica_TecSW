package edu.uclm.esi.tysweb.bealquileres.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configure(http))  // Aplica nuestra CorsConfig global
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()         // Permite todas las peticiones sin autenticación
            )
            .httpBasic(basic -> basic.disable())  // Desactiva la autenticación Basic
            .formLogin(form -> form.disable());   // Desactiva el formulario de login

        return http.build();
    }
}
