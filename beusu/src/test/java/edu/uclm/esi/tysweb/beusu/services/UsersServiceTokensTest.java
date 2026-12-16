package edu.uclm.esi.tysweb.beusu.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.beusu.dao.UserDao;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.security.Tokens;

/**
 * Tokens de un solo uso y caducidad (RN-CUE-03/04, RC-SEC-01/04, RT-CONF-01/02).
 * La caducidad se prueba con un Clock adelantado, sin esperar el tiempo real.
 */
class UsersServiceTokensTest {

    private UserDao dao;
    private ConfirmationEmailSender mail;
    private UsersService service;

    @BeforeEach
    void setUp() {
        dao = mock(UserDao.class);
        mail = mock(ConfirmationEmailSender.class);
        service = new UsersService(dao, mock(MunicipioValidator.class), mail, mock(PasswordEncoder.class),
                mock(GoogleAuthClient.class), Duration.ofHours(24), Duration.ofHours(1));
        when(dao.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static User pendiente(String token, Instant caduca) {
        User u = new User();
        u.setEmail("ana@uclm.es");
        u.setConfirmationToken(Tokens.hash(token));
        u.setConfirmationTokenExpiresAt(caduca);
        return u;
    }

    @Test
    void tokenDeConfirmacionCaducadoSeRechazaCon410() {
        User u = pendiente("abc", Instant.now().plus(Duration.ofHours(24)));
        when(dao.findByConfirmationToken(Tokens.hash("abc"))).thenReturn(Optional.of(u));
        // Reloj 25 h por delante: el token de 24 h ya ha caducado
        service.setClock(Clock.offset(Clock.systemDefaultZone(), Duration.ofHours(25)));

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.confirmAccount("abc"));
        assertEquals(HttpStatus.GONE, e.getStatusCode());
        assertFalse(u.isActivo());
    }

    @Test
    void tokenDeConfirmacionVigenteActivaLaCuenta() {
        User u = pendiente("abc", Instant.now().plus(Duration.ofHours(24)));
        when(dao.findByConfirmationToken(Tokens.hash("abc"))).thenReturn(Optional.of(u));
        service.setClock(Clock.offset(Clock.systemDefaultZone(), Duration.ofHours(23)));

        service.confirmAccount("abc");
        assertTrue(u.isActivo());
    }

    @Test
    void elTokenDeRecuperacionSeGuardaComoHashYElCorreoLlevaElTokenEnClaro() {
        User u = new User();
        u.setEmail("ana@uclm.es");
        u.setActivo(true);
        when(dao.findByEmail("ana@uclm.es")).thenReturn(Optional.of(u));

        service.requestPasswordReset("ana@uclm.es");

        ArgumentCaptor<String> enviado = ArgumentCaptor.forClass(String.class);
        verify(mail).sendPasswordReset(eq("ana@uclm.es"), enviado.capture(), anyBoolean());
        assertNotEquals(enviado.getValue(), u.getPasswordResetToken());
        assertEquals(Tokens.hash(enviado.getValue()), u.getPasswordResetToken());
    }

    @Test
    void pedirOtroTokenDeRecuperacionInvalidaElAnterior() {
        User u = new User();
        u.setEmail("ana@uclm.es");
        u.setActivo(true);
        when(dao.findByEmail("ana@uclm.es")).thenReturn(Optional.of(u));

        service.requestPasswordReset("ana@uclm.es");
        String primero = u.getPasswordResetToken();
        service.requestPasswordReset("ana@uclm.es");

        assertNotEquals(primero, u.getPasswordResetToken());
    }

    @Test
    void activar2FAOtraVezNoLoDesactiva() {
        User u = new User();
        u.setEmail("ana@uclm.es");
        u.setActivo(true);
        u.setFa2Activated(true);
        u.setSecretKey("SECRETO");
        when(dao.findByEmail("ana@uclm.es")).thenReturn(Optional.of(u));

        assertThrows(IllegalStateException.class, () -> service.activar2FA("ana@uclm.es"));
        assertTrue(u.getFa2Activated());
        assertEquals("SECRETO", u.getSecretKey());
    }
}
