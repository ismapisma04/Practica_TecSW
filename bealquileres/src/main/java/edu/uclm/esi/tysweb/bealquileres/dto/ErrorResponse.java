package edu.uclm.esi.tysweb.bealquileres.dto;

import java.time.Instant;

/** Formato uniforme de error HTTP (DA-ERR-01), igual que en beusu. */
public record ErrorResponse(Instant timestamp, int status, String error, String message) {

    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(Instant.now(), status, error, message);
    }
}
