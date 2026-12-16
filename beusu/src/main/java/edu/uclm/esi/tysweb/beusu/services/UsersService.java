package edu.uclm.esi.tysweb.beusu.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.model.Firma;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.dao.FirmaDao;
import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import java.util.Arrays;
import java.util.Base64;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import edu.uclm.esi.tysweb.beusu.security.Tokens;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.NewPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;

@Service
public class UsersService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UsersService.class);

    private final UserDao dao;
    private final MunicipioValidator municipioValidator;
    private final ConfirmationEmailSender confirmationEmailSender;
    private final PasswordEncoder passwordEncoder;
    private final GoogleAuthClient googleAuth;
    private final Duration confirmationTokenValidity;
    private final Duration passwordResetTokenValidity;
    private final Duration sessionTokenValidity;
    /** Por setter para no cambiar los constructores que usan los tests */
    private FirmaDao firmaDao;

    @Autowired
    public void setFirmaDao(FirmaDao firmaDao) {
        this.firmaDao = firmaDao;
    }

    /**
     * Reloj inyectable (RT-CONF-01/02): en las pruebas se sustituye por uno adelantado
     * (Clock.offset) para comprobar que un token caducado se rechaza sin esperar.
     */
    private Clock clock = Clock.systemDefaultZone();

    @Autowired
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    /**
     * Ejecutor de correos que no deben retrasar la respuesta (RC-SEC-03). Por defecto
     * síncrono (pruebas unitarias); en Spring, el pool de tareas de la aplicación.
     */
    private Executor mailExecutor = Runnable::run;

    @Autowired
    public void setMailExecutor(@Qualifier("applicationTaskExecutor") Executor mailExecutor) {
        this.mailExecutor = mailExecutor;
    }

    private Instant ahora() {
        return Instant.now(clock);
    }

    /** Ejecuta la tarea en segundo plano cuando la transacción actual haya hecho commit. */
    private void enSegundoPlanoTrasCommit(Runnable tarea) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    mailExecutor.execute(tarea);
                }
            });
        } else {
            mailExecutor.execute(tarea);
        }
    }

    @Autowired
    public UsersService(UserDao dao, MunicipioValidator municipioValidator,
            ConfirmationEmailSender confirmationEmailSender, PasswordEncoder passwordEncoder,
            GoogleAuthClient googleAuth,
            @Value("${app.confirmation-token-validity:24h}") Duration confirmationTokenValidity,
            @Value("${app.password-reset-token-validity:1h}") Duration passwordResetTokenValidity,
            @Value("${token.sesion.caducidad.minutos:1440}") long sessionTokenMinutes) {
        this.dao = dao;
        this.municipioValidator = municipioValidator;
        this.confirmationEmailSender = confirmationEmailSender;
        this.passwordEncoder = passwordEncoder;
        this.googleAuth = googleAuth;
        this.confirmationTokenValidity = confirmationTokenValidity;
        this.passwordResetTokenValidity = passwordResetTokenValidity;
        this.sessionTokenValidity = Duration.ofMinutes(sessionTokenMinutes);
    }

    public UsersService(UserDao dao, MunicipioValidator municipioValidator,
            ConfirmationEmailSender confirmationEmailSender, PasswordEncoder passwordEncoder,
            GoogleAuthClient googleAuth, Duration confirmationTokenValidity, Duration passwordResetTokenValidity) {
        this(dao, municipioValidator, confirmationEmailSender, passwordEncoder, googleAuth,
                confirmationTokenValidity, passwordResetTokenValidity, 1440);
    }

    public UsersService(UserDao dao, MunicipioValidator validator, ConfirmationEmailSender sender) {
        this(dao, validator, sender,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(),
                new GoogleAuthClient(),
                Duration.ofHours(24), Duration.ofHours(1), 1440);
    }

    public UsersService(UserDao dao, MunicipioValidator validator, ConfirmationEmailSender sender, GoogleAuthClient googleAuth) {
        this(dao, validator, sender,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(),
                googleAuth,
                Duration.ofHours(24), Duration.ofHours(1), 1440);
    }

    /** Registro de empleado de ayuntamiento (RN-CUE-02: el municipio se valida con idee.es). */
    @Transactional
    public User registerMunicipio(RegistroRequest body) {
        if (!body.pwd1().equals(body.pwd2())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        }
        User currentUser = comprobarCuentaNoActiva(body.email());
        if (!municipioValidator.exists(body.municipio())) {
            // 404: lo exige el escenario alternativo 3 del caso de uso Registro
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El municipio indicado no existe");
        }
        String token = nuevoToken();
        // En la BD solo se guarda el hash del token; el correo lleva el token en claro (RC-SEC-01)
        User user = new User(body, Tokens.hash(token), ahora().plus(confirmationTokenValidity));
        user.setTipo(User.EMPLEADO);
        return guardarYEnviarConfirmacion(currentUser, user, body.pwd1(), token);
    }

    /** Registro de ciudadano: sin municipio (RN-CIU-01). La cuota de 100 euros se paga después (RN-CIU-02). */
    @Transactional
    public User registerCiudadano(RegistroCiudadanoRequest body) {
        if (!body.pwd1().equals(body.pwd2())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        }
        byte[] firmaPng = decodificarFirma(body.firma());
        User currentUser = comprobarCuentaNoActiva(body.email());
        // Misma transacción que el registro: si falla el correo, tampoco queda la firma (RC-REL-01)
        firmaDao.save(new Firma(body.email(), firmaPng));
        String token = nuevoToken();
        User user = new User();
        user.setNombre(body.nombre());
        user.setApellidos(body.apellidos());
        user.setEmail(body.email());
        user.setTipo(User.CIUDADANO);
        user.setCuotaPagada(false);
        user.setConfirmationToken(Tokens.hash(token));
        user.setConfirmationTokenExpiresAt(ahora().plus(confirmationTokenValidity));
        return guardarYEnviarConfirmacion(currentUser, user, body.pwd1(), token);
    }

    /** Tamaño máximo de la imagen de la firma (un canvas de firma ocupa decenas de KB) */
    private static final int FIRMA_MAX_BYTES = 512 * 1024;
    private static final String FIRMA_PREFIJO = "data:image/png;base64,";
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    /** Convierte el data URL del canvas en los bytes PNG, comprobando que de verdad es un PNG. 400 si no. */
    static byte[] decodificarFirma(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith(FIRMA_PREFIJO))
            throw new IllegalArgumentException("La firma debe ser una imagen PNG");
        byte[] png;
        try {
            png = Base64.getDecoder().decode(dataUrl.substring(FIRMA_PREFIJO.length()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La firma no es una imagen válida");
        }
        if (png.length > FIRMA_MAX_BYTES)
            throw new IllegalArgumentException("La imagen de la firma es demasiado grande");
        if (png.length < PNG_MAGIC.length || !Arrays.equals(Arrays.copyOf(png, PNG_MAGIC.length), PNG_MAGIC))
            throw new IllegalArgumentException("La firma no es una imagen PNG válida");
        return png;
    }

    /** Firma del usuario de la sesión (se muestra cada vez que inicia sesión). 404 si no tiene. */
    @Transactional(readOnly = true)
    public byte[] getFirma(String sessionToken) {
        User user = validateSession(sessionToken);
        return firmaDao.findById(user.getEmail())
                .map(Firma::getImagen)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay firma registrada"));
    }

    /** RN-CUE-05: si existe pero no está activa, se sustituye. Si está activa: 409. */
    private User comprobarCuentaNoActiva(String email) {
        User currentUser = dao.findByEmail(email).orElse(null);
        if (currentUser != null && currentUser.isActivo()) {
            // 409: el recurso (la cuenta) ya existe en un estado incompatible con la petición
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta ya está activa");
        }
        return currentUser;
    }

    /**
     * Token de un solo uso: UUID aleatorio, generado con SecureRandom (122 bits de
     * entropía). Un número secuencial o la hora serían predecibles.
     */
    private static String nuevoToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private User guardarYEnviarConfirmacion(User previo, User user, String pwd, String token) {
        if (previo != null) {
            dao.delete(previo);
            dao.flush();
        }
        user.setPassword(passwordEncoder.encode(pwd));
        User savedUser = dao.save(user);
        try {
            confirmationEmailSender.send(savedUser.getEmail(), token, savedUser.isCiudadano());
        } catch (RuntimeException e) {
            // La excepción hace rollback: no queda una cuenta sin correo de confirmación (RC-REL-01)
            LOGGER.error("No se ha podido enviar el correo de confirmación: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido enviar el correo de confirmación. Inténtalo más tarde.");
        }
        LOGGER.info("Registro guardado: id={}, tipo={}, municipio={}", savedUser.getId(),
                savedUser.getTipo(), savedUser.getMunicipio());
        return savedUser;
    }

    /**
     * Confirmar cuenta. El token NO se borra al usarse, para poder distinguir:
     * 404 token inexistente, 409 cuenta ya activa (escenario alt. 2), 410 token caducado (alt. 1).
     */
    @Transactional
    public User confirmAccount(String token) {
        User user = dao.findByConfirmationToken(Tokens.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El enlace de confirmación no existe"));
        if (user.isActivo())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta ya estaba confirmada");
        if (user.getConfirmationTokenExpiresAt() == null || user.getConfirmationTokenExpiresAt().isBefore(ahora()))
            throw new ResponseStatusException(HttpStatus.GONE,
                    "El enlace de confirmación ha caducado. Vuelve a registrarte.");
        user.setActivo(true);
        user.setConfirmedAt(ahora());
        dao.save(user);
        try {
            confirmationEmailSender.sendAccountConfirmed(user.getEmail());
        } catch (RuntimeException e) {
            // Es solo informativo: la cuenta ya está confirmada
            LOGGER.warn("No se ha podido enviar el aviso de cuenta confirmada: {}", e.getMessage());
        }
        return user;
    }

    @Transactional
    public User confirmar(String token) {
        return confirmAccount(token);
    }

    /**
     * Resultado del login: el usuario, si falta el segundo factor y el token de sesión
     * en claro (en la BD solo queda su hash, así que no se puede leer del usuario).
     */
    public record LoginResult(User user, boolean requires2FA, String sessionToken) {
        public LoginResult(User user, boolean requires2FA) { this(user, requires2FA, null); }
    }

    /**
     * Login (RT-AUT-01): valida credenciales y genera un token de sesión opaco.
     * 401 si las credenciales no son correctas; 403 si la cuenta no está confirmada.
     * Si la cuenta tiene 2FA activado hace falta además el código de Google Authenticator:
     * sin él no se emite ningún token, ni siquiera uno intermedio, así que no hay nada con
     * lo que llamar a bealquileres saltándose el segundo factor (RC-SEC-02).
     */
    @Transactional
    public LoginResult login(LoginRequest request) {
        User user = dao.findByEmail(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas"));
        if (!passwordEncoder.matches(request.password(), user.getPassword()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas");
        if (!user.isActivo())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está confirmada. Revisa tu correo.");
        if (Boolean.TRUE.equals(user.getFa2Activated())) {
            if (request.code() == null)
                return new LoginResult(user, true);
            if (!googleAuth.authorize(user.getSecretKey(), request.code()))
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código de verificación incorrecto");
        }
        String token = UUID.randomUUID().toString();
        user.setSessionToken(Tokens.hash(token), ahora().plus(sessionTokenValidity));
        return new LoginResult(dao.save(user), false, token);
    }

    /** Marca la cuota del ciudadano como pagada (RN-CIU-02). */
    @Transactional
    public void marcarCuotaPagada(String email) {
        User user = dao.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        user.setCuotaPagada(true);
        dao.save(user);
    }

    public Duration getSessionTokenValidity() {
        return sessionTokenValidity;
    }

    /**
     * Solicitar nueva contraseña (RC-SEC-03). La respuesta es la misma exista o no la
     * cuenta, y además tarda lo mismo: el correo se envía en segundo plano, tras el
     * commit. Si se enviara antes de responder, la petición tardaría más solo cuando el
     * correo está registrado y un atacante podría averiguarlo por el tiempo.
     *
     * Al generar un token nuevo se sobrescribe el anterior, que deja de valer
     * (escenario alternativo 2). Se guarda solo su hash.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        User user = dao.findByEmail(email).orElse(null);
        if (user == null || !user.isActivo()) return;
        String token = nuevoToken();
        user.setPasswordResetToken(Tokens.hash(token));
        user.setPasswordResetTokenExpiresAt(ahora().plus(passwordResetTokenValidity));
        dao.save(user);
        boolean ciudadano = user.isCiudadano();
        enSegundoPlanoTrasCommit(() -> {
            try {
                confirmationEmailSender.sendPasswordReset(email, token, ciudadano);
            } catch (RuntimeException e) {
                LOGGER.error("No se ha podido enviar el correo de recuperación: {}", e.getMessage());
            }
        });
    }

    /**
     * Paso 2 de "Crear nueva contraseña": el enlace del correo llega a beusu, que
     * valida el token. Devuelve el usuario o null si no existe o ha caducado
     * (no se distingue cuál de las dos, RC-SEC-03).
     */
    public User validarTokenRecuperacion(String token) {
        if (token == null || token.isBlank()) return null;
        return dao.findByPasswordResetToken(Tokens.hash(token))
                .filter(u -> u.getPasswordResetTokenExpiresAt() != null
                        && u.getPasswordResetTokenExpiresAt().isAfter(ahora()))
                .orElse(null);
    }

    @Transactional
    public void setNewPassword(NewPasswordRequest request) {
        User user = dao.findByPasswordResetToken(Tokens.hash(request.token()))
                .orElseThrow(() -> new IllegalArgumentException("Token de recuperación inválido o caducado"));
        if (user.getPasswordResetTokenExpiresAt() == null
                || user.getPasswordResetTokenExpiresAt().isBefore(ahora()))
            throw new IllegalArgumentException("Token de recuperación inválido o caducado");
        if (!request.password().equals(request.passwordConfirmation()))
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        user.setPassword(passwordEncoder.encode(request.password()));
        // Un solo uso: se invalida en la misma transacción en que se cambia la contraseña
        user.setPasswordResetToken(null);
        user.setPasswordResetTokenExpiresAt(null);
        dao.save(user);
    }

    /**
     * Comprueba que el token de sesión existe y no ha caducado (RT-AUT-02, RC-SEC-02).
     * Si ha caducado lo anula en BD. Lo usan el auto-login de feayto y bealquileres.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public User validateSession(String token) {
        if (token == null || token.isBlank())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Falta el token de sesión");
        User user = dao.findBySessionToken(Tokens.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no válida"));
        if (!user.isActivo())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está confirmada");
        if (user.getSessionTokenExpiresAt() == null || user.getSessionTokenExpiresAt().isBefore(ahora())) {
            user.clearSessionToken();
            dao.save(user);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión caducada");
        }
        return user;
    }

    /** Logout: revoca el token en BD para que una copia interceptada deje de valer. */
    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) return;
        dao.findBySessionToken(Tokens.hash(token)).ifPresent(user -> {
            user.clearSessionToken();
            dao.save(user);
        });
    }

    @Transactional
    public String activar2FA(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("El email no puede estar vacío");
        }
        User user = dao.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con email: " + email));
        if (!user.isActivo()) {
            throw new IllegalStateException("La cuenta no está activa");
        }
        // Si ya está activado, generar un secreto nuevo lo desactivaría con solo tener la
        // sesión abierta (y el código del móvil dejaría de valer): 409
        if (Boolean.TRUE.equals(user.getFa2Activated())) {
            throw new IllegalStateException("La verificación en dos pasos ya está activada");
        }

        String secretKey = googleAuth.createCredentials();
        user.setSecretKey(secretKey);
        user.setFa2Activated(false);
        dao.save(user);

        return googleAuth.getOtpAuthURL(email, secretKey);
    }

    @Transactional
    public boolean confirm2FaCode(Verify2FARequest data) {
        if (data == null || data.email() == null || data.code() == null) {
            throw new IllegalArgumentException("Datos de verificación inválidos");
        }
        return confirm2FaCode(data.email(), data.code());
    }

    @Transactional
    public boolean confirm2FaCode(String email, int code) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("El email no puede estar vacío");
        }
        User user = dao.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado con email: " + email));

        if (user.getSecretKey() == null || user.getSecretKey().isBlank()) {
            throw new IllegalStateException("El usuario no tiene una clave 2FA pendiente de activación");
        }

        boolean valid = googleAuth.authorize(user.getSecretKey(), code);
        if (!valid) {
            throw new IllegalArgumentException("Código 2FA incorrecto");
        }

        user.setFa2Activated(true);
        dao.save(user);
        return true;
    }
}