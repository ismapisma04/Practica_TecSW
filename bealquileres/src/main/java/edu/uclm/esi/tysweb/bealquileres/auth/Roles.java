package edu.uclm.esi.tysweb.bealquileres.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.UsuarioSesionDto;

/** Comprobaciones de tipo de cuenta: 403 si la operación no es para ese actor. */
public final class Roles {
    private Roles() { }

    public static String municipioDeEmpleado(UsuarioSesionDto u) {
        if (u.esCiudadano() || u.municipio() == null || u.municipio().isBlank())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Operación reservada a empleados de ayuntamiento");
        return u.municipio();
    }

    public static void ciudadano(UsuarioSesionDto u) {
        if (!u.esCiudadano())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Operación reservada a ciudadanos");
    }
}
