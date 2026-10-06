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

@Service
public class UsersService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UsersService.class);

    private final UserDao dao;
    private final MunicipioValidator municipioValidator;
    private final ConfirmationEmailSender confirmationEmailSender;
    private final PasswordEncoder passwordEncoder;
    private final Duration confirmationTokenValidity;
    private final Duration passwordResetTokenValidity;

    @Autowired
    public UsersService(UserDao dao, MunicipioValidator municipioValidator,
            ConfirmationEmailSender confirmationEmailSender, PasswordEncoder passwordEncoder,
            @Value("${app.confirmation-token-validity:24h}") Duration confirmationTokenValidity,
            @Value("${app.password-reset-token-validity:1h}") Duration passwordResetTokenValidity) {
        this.dao = dao;
        this.municipioValidator = municipioValidator;
        this.confirmationEmailSender = confirmationEmailSender;
        this.passwordEncoder = passwordEncoder;
        this.confirmationTokenValidity = confirmationTokenValidity;
        this.passwordResetTokenValidity = passwordResetTokenValidity;
    }

    public UsersService(UserDao dao, MunicipioValidator validator, ConfirmationEmailSender sender) {
        this(dao, validator, sender,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(),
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
}