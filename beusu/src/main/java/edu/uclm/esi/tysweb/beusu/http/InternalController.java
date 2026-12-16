package edu.uclm.esi.tysweb.beusu.http;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.services.ConfirmationEmailSender;

/**
 * Operaciones que solo pueden pedir los otros backends, con la clave compartida
 * (cabecera X-Internal-Key). bealquileres no tiene servicio de correo: cuando un
 * alquiler supera la duración máxima le pide a beusu que avise al ciudadano,
 * reutilizando el servicio de correo existente.
 */
@RestController
@RequestMapping("/internal")
public class InternalController {

    public record AvisoExcedido(String email, String matricula, long minutos) { }

    private final ConfirmationEmailSender mail;
    private final byte[] clave;

    public InternalController(ConfirmationEmailSender mail, @Value("${internal.api-key:}") String clave) {
        this.mail = mail;
        this.clave = clave.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping("/avisos/alquiler-excedido")
    public ResponseEntity<Void> alquilerExcedido(@RequestHeader(name = "X-Internal-Key", required = false) String recibida,
            @RequestBody AvisoExcedido aviso) {
        comprobarClave(recibida);
        if (aviso == null || aviso.email() == null || aviso.email().isBlank())
            throw new IllegalArgumentException("Falta el correo del ciudadano");
        try {
            mail.sendAlquilerExcedido(aviso.email(), aviso.matricula(), aviso.minutos());
        } catch (RuntimeException e) {
            // bealquileres lo volverá a pedir en su siguiente pasada (RC-DISP-01)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No se ha podido enviar el correo");
        }
        return ResponseEntity.noContent().build();
    }

    private void comprobarClave(String recibida) {
        // Comparación en tiempo constante; sin clave configurada se rechaza todo
        if (clave.length == 0 || recibida == null
                || !MessageDigest.isEqual(clave, recibida.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clave interna no válida");
    }
}
