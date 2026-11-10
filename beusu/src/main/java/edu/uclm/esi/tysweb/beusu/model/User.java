package edu.uclm.esi.tysweb.beusu.model;

import java.util.UUID;
import java.time.Instant;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * User
 */
@Entity
public class User {

    @Id @Column(length=36)
    private String id;
    @Column(nullable=false)
    private String nombre;
    @Column(nullable=false)
    private String apellidos;

    @Column(unique=true, nullable=false)
    private String email;
    // Solo para empleados de ayuntamiento: el ciudadano no tiene municipio (RN-CIU-01)
    private String municipio;
    private Double latitud;
    private Double longitud;
    /** EMPLEADO o CIUDADANO. null en filas antiguas = EMPLEADO */
    @Column(length = 16)
    private String tipo;
    /** RN-CIU-02: el ciudadano ha pagado la cuota única de 100 euros */
    private Boolean cuotaPagada;
    @Column(nullable=false)
    private String password;

    private boolean activo;
    @Column(unique=true, length=64)
    private String confirmationToken;
    private Instant confirmationTokenExpiresAt;
    private Instant createdAt;
    private Instant confirmedAt;
    @Column(unique=true, length=64)
    private String passwordResetToken;
    private Instant passwordResetTokenExpiresAt;
    // Token de sesión (RT-AUT-01): opaco, único e indexado para buscarlo rápido
    @Column(unique=true, length=64)
    private String sessionToken;
    // Instante de inicio de sesión y de caducidad (RC-SEC-04)
    private Instant horaSessionToken;
    private Instant sessionTokenExpiresAt;
    private String secretKey;
    private Boolean fa2Activated = false;

    public User() {
        this.id = UUID.randomUUID().toString();
    }

    public User(RegistroRequest request, String confirmationToken, Instant confirmationTokenExpiresAt){
        this();
        this.nombre = request.nombre();
        this.apellidos = request.apellidos();
        this.email = request.email();
        this.municipio = request.municipio();
        this.latitud = request.latitud();
        this.longitud = request.longitud();
        this.password = request.pwd1();
        this.confirmationToken = confirmationToken;
        this.confirmationTokenExpiresAt = confirmationTokenExpiresAt;
        this.createdAt = Instant.now();
    }

    public static final String EMPLEADO = "EMPLEADO";
    public static final String CIUDADANO = "CIUDADANO";

    public String getTipo() { return tipo == null ? EMPLEADO : tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public boolean isCiudadano() { return CIUDADANO.equals(getTipo()); }
    public boolean isCuotaPagada() { return Boolean.TRUE.equals(cuotaPagada); }
    public void setCuotaPagada(boolean cuotaPagada) { this.cuotaPagada = cuotaPagada; }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMunicipio() {
        return municipio;
    }

    public void setMunicipio(String municipio) {
        this.municipio = municipio;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public String getConfirmationToken() {
        return confirmationToken;
    }

    public void setConfirmationToken(String confirmationToken) {
        this.confirmationToken = confirmationToken;
    }

    public Instant getConfirmationTokenExpiresAt() {
        return confirmationTokenExpiresAt;
    }

    public void setConfirmationTokenExpiresAt(Instant confirmationTokenExpiresAt) {
        this.confirmationTokenExpiresAt = confirmationTokenExpiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(Instant confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getPasswordResetToken() { return passwordResetToken; }
    public void setPasswordResetToken(String token) { this.passwordResetToken = token; }
    public Instant getPasswordResetTokenExpiresAt() { return passwordResetTokenExpiresAt; }
    public void setPasswordResetTokenExpiresAt(Instant expiresAt) { this.passwordResetTokenExpiresAt = expiresAt; }
    public String getSessionToken() { return sessionToken; }
    public Instant getSessionTokenExpiresAt() { return sessionTokenExpiresAt; }
    public Instant getHoraSessionToken() { return horaSessionToken; }
    public void setSessionToken(String token, Instant expiresAt) {
        this.sessionToken = token;
        this.horaSessionToken = token != null ? Instant.now() : null;
        this.sessionTokenExpiresAt = expiresAt;
    }

    /** Anula la sesión (logout o caducidad). */
    public void clearSessionToken() {
        setSessionToken(null, null);
    }

    /** Alias para exponer el nombre al frontend ("Hola, Pepe"). */
    public String getUserName() {
        return this.nombre;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public Boolean getFa2Activated() {
        return fa2Activated;
    }

    public Boolean isFa2Activated() {
        return fa2Activated;
    }

    public void setFa2Activated(Boolean fa2Activated) {
        this.fa2Activated = fa2Activated;
    }

}
