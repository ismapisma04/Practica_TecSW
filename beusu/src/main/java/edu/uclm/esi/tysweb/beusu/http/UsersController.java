package edu.uclm.esi.tysweb.beusu.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.beans.factory.annotation.Value;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.PasswordResetRequest;
import edu.uclm.esi.tysweb.beusu.dto.NewPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginResponse;
import edu.uclm.esi.tysweb.beusu.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.services.UsersService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestHeader;

@RestController 
@RequestMapping ("/users")
@CrossOrigin ("*")
public class UsersController {
    @Value("${app.frontend.login-url:http://localhost:4200/login}")
    private String loginUrl;
    @Autowired 
    private UsersService usersService;

    @PutMapping ("/registerMunicipio")
    public ResponseEntity<Void> registerMunicipio(@Valid @RequestBody RegistroRequest body) {
        this.usersService.registerMunicipio(body);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/confirm")
    public RedirectView confirm(@RequestParam String token) {
        usersService.confirmAccount(token);
        return new RedirectView(loginUrl);
    }

    @GetMapping("/confirmar")
    public RedirectView confirmar(@RequestParam String token) {
        usersService.confirmAccount(token);
        return new RedirectView(loginUrl);
    }

    /**
     * POST /users/login. Devuelve {sessionToken, nombre, email} y además emite
     * las cookies sessionToken y nombre (Path=/).
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest body) {
        User user = usersService.login(body);
        Duration maxAge = usersService.getSessionTokenValidity();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("sessionToken", user.getSessionToken(), maxAge))
                .header(HttpHeaders.SET_COOKIE, cookie("nombre", user.getUserName(), maxAge))
                .body(new LoginResponse(user.getSessionToken(), user.getUserName(), user.getEmail()));
    }

    @PostMapping("/password-reset")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody PasswordResetRequest body) {
        usersService.requestPasswordReset(body.email());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/password-reset/new")
    public ResponseEntity<Void> newPassword(@Valid @RequestBody NewPasswordRequest body) {
        usersService.setNewPassword(body);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /users/validateSession?sessionToken=... (RT-AUT-02). El token puede llegar
     * como parámetro, como cabecera "sessionToken" o como cookie. Devuelve los datos
     * del usuario (incluido el municipio) o 401 si la sesión no es válida.
     * Se mantiene /session/validate por compatibilidad con la versión anterior.
     */
    @GetMapping({"/validateSession", "/session/validate"})
    public UsuarioSesionDto validateSession(
            @RequestParam(required = false) String sessionToken,
            @RequestParam(required = false) String token,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        String t = firstNonBlank(sessionToken, token, headerToken, cookieToken);
        return UsuarioSesionDto.of(usersService.validateSession(t));
    }

    /** POST /users/logout: anula el token en BD y borra las cookies (Max-Age=0). */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        usersService.logout(firstNonBlank(sessionToken, headerToken, cookieToken));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("sessionToken", "", Duration.ZERO))
                .header(HttpHeaders.SET_COOKIE, cookie("nombre", "", Duration.ZERO))
                .build();
    }

    private static String cookie(String name, String value, Duration maxAge) {
        String encoded = URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
        return ResponseCookie.from(name, encoded).path("/").maxAge(maxAge).sameSite("Lax").build().toString();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values)
            if (v != null && !v.isBlank()) return v;
        return null;
    }

    /**
     * 2FA: requiere sesión válida y SIEMPRE actúa sobre el usuario del token.
     * Antes bastaba con conocer el email de otra persona para regenerar su clave.
     */
    @PostMapping({"/activate2FA", "/activate2fa", "/activar2FA", "/activar2fa"})
    public ResponseEntity<String> activate2FA(
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        User user = usersService.validateSession(firstNonBlank(sessionToken, headerToken, cookieToken));
        return ResponseEntity.ok(usersService.activar2FA(user.getEmail()));
    }

    @PostMapping({"/verify2FACode", "/verify2facode", "/verify2FA", "/verify2fa", "/confirm2FaCode"})
    public ResponseEntity<Void> verify2FACode(@Valid @RequestBody Verify2FARequest body,
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        User user = usersService.validateSession(firstNonBlank(sessionToken, headerToken, cookieToken));
        usersService.confirm2FaCode(user.getEmail(), body.code());
        return ResponseEntity.ok().build();
    }

}
