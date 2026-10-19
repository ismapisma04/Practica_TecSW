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
import org.springframework.security.crypto.password.PasswordEncoder;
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

    @Autowired
    public UsersService(UserDao dao, MunicipioValidator municipioValidator,
            ConfirmationEmailSender confirmationEmailSender, PasswordEncoder passwordEncoder,
            GoogleAuthClient googleAuth,
            @Value("${app.confirmation-token-validity:24h}") Duration confirmationTokenValidity,
            @Value("${app.password-reset-token-validity:1h}") Duration passwordResetTokenValidity) {
        this.dao = dao;
        this.municipioValidator = municipioValidator;
        this.confirmationEmailSender = confirmationEmailSender;
        this.passwordEncoder = passwordEncoder;
        this.googleAuth = googleAuth;
        this.confirmationTokenValidity = confirmationTokenValidity;
        this.passwordResetTokenValidity = passwordResetTokenValidity;
    }

    public UsersService(UserDao dao, MunicipioValidator validator, ConfirmationEmailSender sender) {
        this(dao, validator, sender,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(),
                new GoogleAuthClient(),
                Duration.ofHours(24), Duration.ofHours(1));
    }

    public UsersService(UserDao dao, MunicipioValidator validator, ConfirmationEmailSender sender, GoogleAuthClient googleAuth) {
        this(dao, validator, sender,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(),
                googleAuth,
                Duration.ofHours(24), Duration.ofHours(1));
    }

    @Transactional
    public User registerMunicipio(RegistroRequest body) {
        if (!body.pwd1().equals(body.pwd2())) {
            throw new IllegalArgumentException("Las contraseñas no coinciden");
        }

        User currentUser = dao.findByEmail(body.email()).orElse(null);
        if (currentUser != null && currentUser.isActivo()) {
            throw new IllegalStateException("La cuenta ya está activa");
        }
        if (!municipioValidator.exists(body.municipio())) {
            throw new IllegalArgumentException("El municipio indicado no existe");
        }

        if (currentUser != null) {
            dao.delete(currentUser);
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        Instant expiresAt = Instant.now().plus(confirmationTokenValidity);
        User user = new User(body, token, expiresAt);
        user.setPassword(passwordEncoder.encode(body.pwd1()));
        User savedUser = dao.save(user);
        confirmationEmailSender.send(savedUser.getEmail(), token);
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

    @Transactional
    public String login(LoginRequest request) {
        User user = dao.findByEmail(request.email()).orElse(null);
        if (user == null || !user.isActivo() || !passwordEncoder.matches(request.password(), user.getPassword()))
            throw new IllegalArgumentException("Credenciales incorrectas");
        String token = UUID.randomUUID().toString().replace("-", "");
        user.setSessionToken(token, Instant.now().plus(Duration.ofHours(8)));
        dao.save(user);
        return token;
    }

    @Transactional
    public void requestPasswordReset(String email) {
        User user = dao.findByEmail(email).orElse(null);
        if (user == null || !user.isActivo()) return;
        user.setPasswordResetToken(UUID.randomUUID().toString().replace("-", ""));
        user.setPasswordResetTokenExpiresAt(Instant.now().plus(passwordResetTokenValidity));
        dao.save(user);
        confirmationEmailSender.sendPasswordReset(email, user.getPasswordResetToken());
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

    @Transactional(readOnly = true)
    public boolean validateSession(String token) {
        return dao.findBySessionToken(token).filter(u -> u.isActivo()
                && u.getSessionTokenExpiresAt() != null
                && u.getSessionTokenExpiresAt().isAfter(Instant.now())).isPresent();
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