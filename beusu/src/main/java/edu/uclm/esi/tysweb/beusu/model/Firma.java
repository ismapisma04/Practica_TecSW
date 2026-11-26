package edu.uclm.esi.tysweb.beusu.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;

/**
 * Firma manuscrita del ciudadano, dibujada en un canvas al registrarse y guardada
 * como imagen PNG. Va en una tabla aparte de User para que validateSession (que
 * bealquileres llama en cada petición) no cargue el blob cada vez (RC-PER-01).
 * La clave es el email: si se repite un registro no confirmado (RN-CUE-05), la
 * firma nueva sustituye a la anterior.
 */
@Entity
public class Firma {

    @Id
    private String email;

    @Lob
    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] imagen;

    private Instant fecha;

    public Firma() { }

    public Firma(String email, byte[] imagen) {
        this.email = email;
        this.imagen = imagen;
        this.fecha = Instant.now();
    }

    public String getEmail() { return email; }
    public byte[] getImagen() { return imagen; }
    public Instant getFecha() { return fecha; }
}
