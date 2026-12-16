package edu.uclm.esi.tysweb.beusu;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootApplication
@EnableScheduling
public class BeusuApplication {

	public static void main(String[] args) {
		SpringApplication.run(BeusuApplication.class, args);
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * Reloj del sistema. Se inyecta en lugar de llamar a Instant.now() para que las
	 * pruebas puedan sustituirlo (p. ej. Clock.offset) y comprobar la caducidad de los
	 * tokens sin esperar el tiempo real (RT-CONF-01/02, RN-CUE-03/04).
	 */
	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}

}
