package edu.uclm.esi.tysweb.beusu.services;

import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;
import edu.uclm.esi.tysweb.beusu.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UsersService2FATest {

    private UserDao dao;
    private MunicipioValidator municipioValidator;
    private ConfirmationEmailSender confirmationEmailSender;
    private PasswordEncoder passwordEncoder;
    private GoogleAuthClient googleAuth;
    private UsersService usersService;

    @BeforeEach
    void setUp() {
        dao = Mockito.mock(UserDao.class);
        municipioValidator = Mockito.mock(MunicipioValidator.class);
        confirmationEmailSender = Mockito.mock(ConfirmationEmailSender.class);
        passwordEncoder = Mockito.mock(PasswordEncoder.class);
        googleAuth = Mockito.mock(GoogleAuthClient.class);

        usersService = new UsersService(
                dao,
                municipioValidator,
                confirmationEmailSender,
                passwordEncoder,
                googleAuth,
                Duration.ofHours(24),
                Duration.ofHours(1)
        );
    }

    @Test
    void testActivar2FAUserNotFoundThrowsException() {
        when(dao.findByEmail("inexistente@uclm.es")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> {
            usersService.activar2FA("inexistente@uclm.es");
        });
    }

    @Test
    void testActivar2FAUserNotActiveThrowsException() {
        User user = new User();
        user.setEmail("inactivo@uclm.es");
        user.setActivo(false);
        when(dao.findByEmail("inactivo@uclm.es")).thenReturn(Optional.of(user));

        assertThrows(IllegalStateException.class, () -> {
            usersService.activar2FA("inactivo@uclm.es");
        });
    }

    @Test
    void testActivar2FASuccessful() {
        User user = new User();
        user.setEmail("activo@uclm.es");
        user.setActivo(true);
        when(dao.findByEmail("activo@uclm.es")).thenReturn(Optional.of(user));
        when(googleAuth.createCredentials()).thenReturn("SECRET_KEY_123");
        when(googleAuth.getOtpAuthURL(eq("activo@uclm.es"), eq("SECRET_KEY_123"))).thenReturn("http://qr.url");
        when(dao.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        String qrUrl = usersService.activar2FA("activo@uclm.es");

        assertEquals("http://qr.url", qrUrl);
        assertEquals("SECRET_KEY_123", user.getSecretKey());
        assertFalse(user.getFa2Activated());
        verify(dao, times(1)).save(user);
    }

    @Test
    void testConfirm2FaCodeSuccess() {
        User user = new User();
        user.setEmail("activo@uclm.es");
        user.setActivo(true);
        user.setSecretKey("SECRET_KEY_123");
        user.setFa2Activated(false);

        when(dao.findByEmail("activo@uclm.es")).thenReturn(Optional.of(user));
        when(googleAuth.authorize("SECRET_KEY_123", 123456)).thenReturn(true);
        when(dao.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        boolean confirmed = usersService.confirm2FaCode(new Verify2FARequest("activo@uclm.es", 123456));

        assertTrue(confirmed);
        assertTrue(user.getFa2Activated());
        verify(dao, times(1)).save(user);
    }

    @Test
    void testConfirm2FaCodeInvalidCodeThrowsException() {
        User user = new User();
        user.setEmail("activo@uclm.es");
        user.setActivo(true);
        user.setSecretKey("SECRET_KEY_123");
        user.setFa2Activated(false);

        when(dao.findByEmail("activo@uclm.es")).thenReturn(Optional.of(user));
        when(googleAuth.authorize("SECRET_KEY_123", 999999)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> {
            usersService.confirm2FaCode(new Verify2FARequest("activo@uclm.es", 999999));
        });

        assertFalse(user.getFa2Activated());
        verify(dao, never()).save(any(User.class));
    }
}
