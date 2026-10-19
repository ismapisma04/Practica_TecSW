package edu.uclm.esi.tysweb.beusu.services;

import org.springframework.stereotype.Service;
import com.warrenstrange.googleauth.GoogleAuthenticator;
import com.warrenstrange.googleauth.GoogleAuthenticatorKey;
import com.warrenstrange.googleauth.GoogleAuthenticatorQRGenerator;

@Service
public class GoogleAuthClient {

    private static final String ISSUER = "UCLM";
    private final GoogleAuthenticator gAuth;

    public GoogleAuthClient() {
        this.gAuth = new GoogleAuthenticator();
    }

    public GoogleAuthClient(GoogleAuthenticator gAuth) {
        this.gAuth = gAuth;
    }

    public String createCredentials() {
        GoogleAuthenticatorKey credentials = this.gAuth.createCredentials();
        return credentials.getKey();
    }

    public String getOtpAuthURL(String email, String key) {
        GoogleAuthenticatorKey credentials = new GoogleAuthenticatorKey.Builder(key).build();
        return GoogleAuthenticatorQRGenerator.getOtpAuthURL(ISSUER, email, credentials);
    }

    public String getOtpAuthTotpURL(String email, String key) {
        GoogleAuthenticatorKey credentials = new GoogleAuthenticatorKey.Builder(key).build();
        return GoogleAuthenticatorQRGenerator.getOtpAuthTotpURL(ISSUER, email, credentials);
    }

    public Boolean authorize(String secret, int code) {
        if (secret == null || secret.isBlank()) {
            return false;
        }
        return this.gAuth.authorize(secret, code);
    }
}
