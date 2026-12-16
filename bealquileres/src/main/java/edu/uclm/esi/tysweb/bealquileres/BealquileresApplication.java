package edu.uclm.esi.tysweb.bealquileres;

import java.io.Console;
import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class BealquileresApplication {

	public static void main(String[] args) {
		/*Console console = System.console();
		if (console == null) 
            throw new IllegalStateException("La aplicación debe ejecutarse desde una consola");

        String username = console.readLine("Usuario MySQL: ");
        char[] password = console.readPassword("Password MySQL: ");

        System.setProperty("spring.datasource.username", username);
        System.setProperty("spring.datasource.password", new String(password));*/

		SpringApplication.run(BealquileresApplication.class, args);
	}

	/**
	 * Reloj inyectable: las pruebas lo sustituyen (Clock.offset) para comprobar la
	 * caducidad de la preasignación sin esperar 30 minutos (RN-COM-02, RC-CON-03).
	 */
	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}

}
