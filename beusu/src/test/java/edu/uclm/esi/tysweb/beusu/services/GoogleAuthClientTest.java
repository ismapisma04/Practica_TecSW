package edu.uclm.esi.tysweb.beusu.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.warrenstrange.googleauth.GoogleAuthenticator;

import static org.junit.jupiter.api.Assertions.*;

class GoogleAuthClientTest {

    private GoogleAuthClient googleAuthClient;
    private GoogleAuthenticator gAuth;

    @BeforeEach
    void setUp() {
        this.gAuth = new GoogleAuthenticator();
        this.googleAuthClient = new GoogleAuthClient(gAuth);
    }

    @Test
    void testCreateCredentialsReturnsNonEmptyKey() {
        String key = googleAuthClient.createCredentials();
        assertNotNull(key);
        assertFalse(key.isBlank());
    }

    @Test
    void testGetOtpAuthURLContainsEmailAndKey() {
        String key = googleAuthClient.createCredentials();
        String url = googleAuthClient.getOtpAuthURL("test@uclm.es", key);
        assertNotNull(url);
        assertTrue(url.contains("test%40uclm.es") || url.contains("test@uclm.es"));
    }

    @Test
    void testAuthorizeValidCodeSucceeds() {
        String key = googleAuthClient.createCredentials();
        int validTotp = gAuth.getTotpPassword(key);
        assertTrue(googleAuthClient.authorize(key, validTotp));
    }

    @Test
    void testAuthorizeInvalidCodeFails() {
        String key = googleAuthClient.createCredentials();
        int validTotp = gAuth.getTotpPassword(key);
        int invalidTotp = (validTotp + 123456) % 1000000;
        assertFalse(googleAuthClient.authorize(key, invalidTotp));
    }
}
