package edu.uclm.esi.tysweb.beusu.dto;

import java.time.Instant;

/**
 * Formato uniforme de error HTTP (DA-ERR-01). El frontend muestra "message"
 * sin depender de trazas internas (RC-REL-02).
 */
public record ErrorResponse(Instant timestamp, int status, String error, String message) {

    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(Instant.now(), status, error, message);
    }
}
