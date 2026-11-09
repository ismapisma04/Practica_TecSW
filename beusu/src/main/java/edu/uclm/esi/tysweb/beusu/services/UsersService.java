package edu.uclm.esi.tysweb.beusu.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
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

    @Transactional
    public User registerMunicipio(RegistroRequest body) {
        if (!body.pwd1().equals(body.pwd2())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        }

        User currentUser = dao.findByEmail(body.email()).orElse(null);
        if (currentUser != null && currentUser.isActivo()) {
            // 409: el recurso (la cuenta) ya existe en un estado incompatible con la petición
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta ya está activa");
        }
        if (!municipioValidator.exists(body.municipio())) {
            // 404: lo exige el escenario alternativo 3 del caso de uso Registro
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El municipio indicado no existe");
        }

        if (currentUser != null) {
            dao.delete(currentUser);
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        Instant expiresAt = Instant.now().plus(confirmationTokenValidity);
        User user = new User(body, token, expiresAt);
        user.setPassword(passwordEncoder.encode(body.pwd1()));
        User savedUser = dao.save(user);
        try {
            confirmationEmailSender.send(savedUser.getEmail(), token);
        } catch (RuntimeException e) {
            // La excepción hace rollback: no queda una cuenta sin correo de confirmación (RC-REL-01)
            LOGGER.error("No se ha podido enviar el correo de confirmación: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se ha podido enviar el correo de confirmación. Inténtalo más tarde.");
        }
        LOGGER.info("User registration persisted: id={}, email={}, municipio={}, active={}",
                savedUser.getId(), savedUser.getEmail(), savedUser.getMunicipio(), savedUser.isActivo());
        return savedUser;
    }

    @Transactional
    public User confirmAccount(String token) {
        User user = dao.findByConfirmationToken(token)
                .orElseThrow(() -> new IllegalArgumentException("Token de confirmación inválido o caducado"));
        if (user.isActivo() || user.getConfirmationTokenExpiresAt() == null
                || user.getConfirmationTokenExpiresAt().isBefore(Instant.now()))
            throw new IllegalStateException("Token de confirmación inválido o caducado");
        user.setActivo(true);
        user.setConfirmedAt(Instant.now());
        user.setConfirmationToken(null);
        user.setConfirmationTokenExpiresAt(null);
        dao.save(user);
        confirmationEmailSender.sendAccountConfirmed(user.getEmail());
        return user;
    }

    @Transactional
    public User confirmar(String token) {
        return confirmAccount(token);
    }

    /**
     * Login (RT-AUT-01): valida credenciales y genera un token de sesión opaco.
     * 401 si las credenciales no son correctas; 403 si la cuenta no está confirmada.
     */
    @Transactional
    public User login(LoginRequest request) {
        User user = dao.findByEmail(request.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas"));
        if (!passwordEncoder.matches(request.password(), user.getPassword()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciales incorrectas");
        if (!user.isActivo())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está confirmada. Revisa tu correo.");
        String token = UUID.randomUUID().toString();
        user.setSessionToken(token, Instant.now().plus(sessionTokenValidity));
        return dao.save(user);
    }

    public Duration getSessionTokenValidity() {
        return sessionTokenValidity;
    }

    @Transactional
    public void requestPasswordReset(String email) {
        User user = dao.findByEmail(email).orElse(null);
        if (user == null || !user.isActivo()) return;
        user.setPasswordResetToken(UUID.randomUUID().toString().replace("-", ""));
        user.setPasswordResetTokenExpiresAt(Instant.now().plus(passwordResetTokenValidity));
        dao.save(user);
        try {
            confirmationEmailSender.sendPasswordReset(email, user.getPasswordResetToken());
        } catch (RuntimeException e) {
            // RC-SEC-03: si aquí se propagara un 500 SOLO para correos registrados, la
            // respuesta revelaría qué correos existen. Se registra y se responde igual.
            LOGGER.error("No se ha podido enviar el correo de recuperación: {}", e.getMessage());
        }
    }

    @Transactional
    public void setNewPassword(NewPasswordRequest request) {
        User user = dao.findByPasswordResetToken(request.token())
                .orElseThrow(() -> new IllegalArgumentException("Token de recuperación inválido o caducado"));
        if (user.getPasswordResetTokenExpiresAt() == null
                || user.getPasswordResetTokenExpiresAt().isBefore(Instant.now()))
            throw new IllegalArgumentException("Token de recuperación inválido o caducado");
        if (!request.password().equals(request.passwordConfirmation()))
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        user.setPassword(passwordEncoder.encode(request.password()));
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
        User user = dao.findBySessionToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesión no válida"));
        if (!user.isActivo())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está confirmada");
        if (user.getSessionTokenExpiresAt() == null || user.getSessionTokenExpiresAt().isBefore(Instant.now())) {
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
        dao.findBySessionToken(token).ifPresent(user -> {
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