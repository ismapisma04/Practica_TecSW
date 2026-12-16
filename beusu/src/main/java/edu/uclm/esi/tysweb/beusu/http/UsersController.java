package edu.uclm.esi.tysweb.beusu.http;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.HtmlUtils;

import edu.uclm.esi.tysweb.beusu.dto.LoginRequest;
import edu.uclm.esi.tysweb.beusu.dto.LoginResponse;
import edu.uclm.esi.tysweb.beusu.dto.NewPasswordRequest;
import edu.uclm.esi.tysweb.beusu.dto.PasswordResetRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroCiudadanoRequest;
import edu.uclm.esi.tysweb.beusu.dto.RegistroRequest;
import edu.uclm.esi.tysweb.beusu.dto.UsuarioSesionDto;
import edu.uclm.esi.tysweb.beusu.dto.Verify2FARequest;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.security.Tokens;
import edu.uclm.esi.tysweb.beusu.services.UsersService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/users")
@CrossOrigin("*")
public class UsersController {

    @Value("${app.frontend.ayto-url:http://localhost:4200}")
    private String aytoUrl;
    @Value("${app.frontend.ciudadano-url:http://localhost:4201}")
    private String ciudadanoUrl;

    @Autowired
    private UsersService usersService;

    // ------------------------------------------------------------------ Registro

    /** Registro de empleado de ayuntamiento (feayto). */
    @PutMapping("/registerMunicipio")
    public ResponseEntity<Void> registerMunicipio(@Valid @RequestBody RegistroRequest body) {
        this.usersService.registerMunicipio(body);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** Registro de ciudadano (feus): sin municipio. */
    @PutMapping("/registerCiudadano")
    public ResponseEntity<Void> registerCiudadano(@Valid @RequestBody RegistroCiudadanoRequest body) {
        this.usersService.registerCiudadano(body);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * Enlace del correo de confirmación. Si va bien, redirige al login del frontend que
     * corresponda. Si no, mantiene el código 4XX (404 no existe, 409 ya activa, 410
     * caducado; DA-HTTP-01) pero, como lo abre un navegador, responde con una página que
     * explica qué pasa y lleva al registro o al login, en lugar de un JSON.
     */
    @GetMapping({"/confirm", "/confirmar"})
    public ResponseEntity<String> confirm(@RequestParam String token, @RequestParam(required = false) String f) {
        try {
            User user = usersService.confirmAccount(token);
            return ResponseEntity.status(HttpStatus.FOUND)
                    .location(URI.create(frontendDe(user) + "/login?confirmed=true"))
                    .build();
        } catch (ResponseStatusException e) {
            String base = "c".equals(f) ? ciudadanoUrl : aytoUrl;
            boolean yaActiva = e.getStatusCode().value() == HttpStatus.CONFLICT.value();
            String html = paginaConfirmacionFallida(e.getReason(),
                    yaActiva ? base + "/login" : base + "/registro",
                    yaActiva ? "Ir a iniciar sesión" : "Volver a registrarme");
            return ResponseEntity.status(e.getStatusCode())
                    .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                    .cacheControl(CacheControl.noStore())
                    .body(html);
        }
    }

    private static String paginaConfirmacionFallida(String mensaje, String enlace, String textoEnlace) {
        return """
                <!doctype html>
                <html lang="es"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>No se ha podido confirmar la cuenta</title>
                <style>
                  body{margin:0;min-height:100vh;display:grid;place-items:center;background:#f0fdfa;
                       font-family:'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#0f172a}
                  main{max-width:440px;margin:1rem;padding:2rem;border-radius:20px;background:#fff;
                       box-shadow:0 10px 30px rgba(15,23,42,.08);text-align:center}
                  h1{font-size:1.35rem;margin:.5rem 0}
                  p{color:#334155;line-height:1.5}
                  a{display:inline-block;margin-top:1rem;padding:.75rem 1.4rem;border-radius:12px;
                    background:#0f766e;color:#fff;font-weight:700;text-decoration:none}
                </style></head>
                <body><main>
                  <div style="font-size:2.5rem" aria-hidden="true">⚠️</div>
                  <h1>No se ha podido confirmar la cuenta</h1>
                  <p>%s</p>
                  <a href="%s">%s</a>
                </main></body></html>
                """.formatted(HtmlUtils.htmlEscape(mensaje == null ? "El enlace no es válido." : mensaje),
                        HtmlUtils.htmlEscape(enlace), HtmlUtils.htmlEscape(textoEnlace));
    }

    // ------------------------------------------------------------------ Sesión

    /**
     * POST /users/login. Devuelve {sessionToken, nombre, email, tipo} y además emite
     * las cookies sessionToken y nombre (Path=/). Si la cuenta tiene 2FA y no se ha
     * enviado "code", responde requires2FA=true sin token.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest body) {
        UsersService.LoginResult result = usersService.login(body);
        User user = result.user();
        if (result.requires2FA())
            return ResponseEntity.ok(new LoginResponse(null, user.getUserName(), user.getEmail(), user.getTipo(), true));
        Duration maxAge = usersService.getSessionTokenValidity();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("sessionToken", result.sessionToken(), maxAge))
                .header(HttpHeaders.SET_COOKIE, cookie("nombre", user.getUserName(), maxAge))
                .body(new LoginResponse(result.sessionToken(), user.getUserName(), user.getEmail(), user.getTipo(), false));
    }

    /**
     * GET /users/validateSession (RT-AUT-02). El token llega preferentemente en la
     * cabecera "Authorization: Bearer ..." (así lo envía bealquileres y no queda en
     * ningún log de URLs, RC-SEC-05); por compatibilidad se aceptan también la cabecera
     * "sessionToken", el parámetro y la cookie. Devuelve los datos del usuario (incluido
     * el municipio) o 401 si la sesión no es válida.
     */
    @GetMapping({"/validateSession", "/session/validate"})
    public UsuarioSesionDto validateSession(
            @RequestParam(required = false) String sessionToken,
            @RequestParam(required = false) String token,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        String t = Tokens.firstNonBlank(Tokens.bearer(authorization), headerToken, sessionToken, token, cookieToken);
        return UsuarioSesionDto.of(usersService.validateSession(t));
    }

    /** POST /users/logout: anula el token en BD y borra las cookies (Max-Age=0). */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        usersService.logout(Tokens.firstNonBlank(Tokens.bearer(authorization), headerToken, sessionToken, cookieToken));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("sessionToken", "", Duration.ZERO))
                .header(HttpHeaders.SET_COOKIE, cookie("nombre", "", Duration.ZERO))
                .build();
    }

    /**
     * GET /users/firma: imagen PNG de la firma del ciudadano de la sesión. feus la
     * muestra cada vez que el ciudadano inicia sesión. No se cachea: es un dato personal.
     */
    @GetMapping(value = "/firma", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> firma(
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        byte[] png = usersService.getFirma(Tokens.firstNonBlank(Tokens.bearer(authorization), headerToken, sessionToken, cookieToken));
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(png);
    }

    // ------------------------------------------------------------------ Contraseña

    @PostMapping("/password-reset")
    public ResponseEntity<Void> requestReset(@Valid @RequestBody PasswordResetRequest body) {
        usersService.requestPasswordReset(body.email());
        return ResponseEntity.noContent().build();
    }

    /**
     * Enlace del correo de recuperación (caso de uso Crear nueva contraseña, pasos 1-3):
     * beusu valida el token y redirige a la página de cambio de contraseña del frontend.
     * Si no vale, redirige con ?invalid=true sin decir si caducó o no existe.
     */
    @GetMapping("/password-reset/validate")
    public RedirectView validateReset(@RequestParam String token, @RequestParam(required = false) String f) {
        User user = usersService.validarTokenRecuperacion(token);
        String base = user != null ? frontendDe(user) : ("c".equals(f) ? ciudadanoUrl : aytoUrl);
        if (user == null)
            return new RedirectView(base + "/new-password?invalid=true");
        return new RedirectView(base + "/new-password?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8));
    }

    @PostMapping("/password-reset/new")
    public ResponseEntity<Void> newPassword(@Valid @RequestBody NewPasswordRequest body) {
        usersService.setNewPassword(body);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------------ 2FA

    /**
     * 2FA: requiere sesión válida y SIEMPRE actúa sobre el usuario del token.
     */
    @PostMapping({"/activate2FA", "/activate2fa", "/activar2FA", "/activar2fa"})
    public ResponseEntity<String> activate2FA(
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        User user = usersService.validateSession(Tokens.firstNonBlank(Tokens.bearer(authorization), headerToken, sessionToken, cookieToken));
        return ResponseEntity.ok(usersService.activar2FA(user.getEmail()));
    }

    @PostMapping({"/verify2FACode", "/verify2facode", "/verify2FA", "/verify2fa", "/confirm2FaCode"})
    public ResponseEntity<Void> verify2FACode(@Valid @RequestBody Verify2FARequest body,
            @RequestParam(required = false) String sessionToken,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String headerToken,
            @CookieValue(name = "sessionToken", required = false) String cookieToken) {
        User user = usersService.validateSession(Tokens.firstNonBlank(Tokens.bearer(authorization), headerToken, sessionToken, cookieToken));
        usersService.confirm2FaCode(user.getEmail(), body.code());
        return ResponseEntity.ok().build();
    }

    // ------------------------------------------------------------------ Auxiliares

    private String frontendDe(User user) {
        return user.isCiudadano() ? ciudadanoUrl : aytoUrl;
    }

    private static String cookie(String name, String value, Duration maxAge) {
        String encoded = URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
        return ResponseCookie.from(name, encoded).path("/").maxAge(maxAge).sameSite("Lax").build().toString();
    }
}
