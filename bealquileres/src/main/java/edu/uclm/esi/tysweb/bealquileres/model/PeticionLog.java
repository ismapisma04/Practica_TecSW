package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * Registro histórico de una petición recibida (RC-AUD-01, RC-AUD-02).
 * Nunca guarda cuerpo, query string ni cabeceras: ahí viajan contraseñas y
 * tokens (RC-SEC-05).
 */
@Entity
@Table(name = "peticion_log", indexes = @Index(columnList = "instante"))
public class PeticionLog {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant instante;
    @Column(length = 10, nullable = false)
    private String metodo;
    @Column(length = 512, nullable = false)
    private String recurso;
    private int estado;
    /** OK (2xx/3xx), ERROR_CLIENTE (4xx) o ERROR_SERVIDOR (5xx) */
    @Column(length = 20)
    private String resultado;
    private long duracionMs;
    @Column(length = 64)
    private String ip;
    /** Email del usuario autenticado (null si la petición no llevaba sesión válida). Nunca el token. */
    @Column(length = 255)
    private String usuario;

    protected PeticionLog() { }

    public PeticionLog(Instant instante, String metodo, String recurso, int estado, long duracionMs, String ip,
            String usuario) {
        this(instante, metodo, recurso, estado, duracionMs, ip);
        this.usuario = usuario;
    }

    public PeticionLog(Instant instante, String metodo, String recurso, int estado, long duracionMs, String ip) {
        this.instante = instante;
        this.metodo = metodo;
        this.recurso = recurso.length() > 512 ? recurso.substring(0, 512) : recurso;
        this.estado = estado;
        this.resultado = estado >= 500 ? "ERROR_SERVIDOR" : estado >= 400 ? "ERROR_CLIENTE" : "OK";
        this.duracionMs = duracionMs;
        this.ip = ip;
    }

    public Long getId() { return id; }
    public Instant getInstante() { return instante; }
    public String getMetodo() { return metodo; }
    public String getRecurso() { return recurso; }
    public int getEstado() { return estado; }
    public String getResultado() { return resultado; }
    public long getDuracionMs() { return duracionMs; }
    public String getIp() { return ip; }
    public String getUsuario() { return usuario; }
}
