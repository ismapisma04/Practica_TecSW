package edu.uclm.esi.tysweb.beusu.http;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dto.ErrorResponse;

/**
 * Gestión uniforme de errores (sección 9.3, DA-ERR-01, RC-REL-02): todos los
 * errores salen como {timestamp, status, error, message}, sin trazas internas.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> status(ResponseStatusException e) {
        return build(e.getStatusCode(), e.getReason());
    }

    /** Errores funcionales previsibles (datos de entrada incorrectos). */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> badRequest(IllegalArgumentException e) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /** Operación incompatible con el estado actual del recurso. */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> conflict(IllegalStateException e) {
        return build(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e) {
        return build(HttpStatus.BAD_REQUEST, "Datos de entrada no válidos");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception e) {
        // Excepciones propias de Spring MVC (ruta inexistente, JSON mal formado, falta un
        // parámetro, método no permitido...) ya traen su código 4XX: no son un 500
        if (e instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            return build(springError.getStatusCode(), springError.getBody().getDetail());
        }
        if (e instanceof org.springframework.http.converter.HttpMessageNotReadableException) {
            return build(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es válido");
        }
        LOGGER.error("Error no controlado", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    private ResponseEntity<ErrorResponse> build(HttpStatusCode status, String message) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        String error = resolved != null ? resolved.getReasonPhrase() : String.valueOf(status.value());
        return ResponseEntity.status(status).body(ErrorResponse.of(status.value(), error, message));
    }
}
