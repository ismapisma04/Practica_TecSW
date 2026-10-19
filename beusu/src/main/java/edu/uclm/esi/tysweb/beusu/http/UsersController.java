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
import edu.uclm.esi.tysweb.beusu.services.UsersService;
import java.util.Map;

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

    @PostMapping("/login")
    public ResponseEntity<String> login(@Valid @RequestBody LoginRequest body) {
        return ResponseEntity.ok(usersService.login(body));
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

    @GetMapping("/session/validate")
    public ResponseEntity<Void> validateSession(@RequestParam String token) {
        return usersService.validateSession(token) ? ResponseEntity.ok().build()
                : ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    @PostMapping({"/activate2FA", "/activate2fa", "/activar2FA", "/activar2fa"})
    public ResponseEntity<String> activate2FA(
            @RequestParam(required = false) String email,
            @RequestBody(required = false) Map<String, String> body) {
        String targetEmail = email != null && !email.isBlank() 
                ? email 
                : (body != null ? body.get("email") : null);
        if (targetEmail == null || targetEmail.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        String qrUrl = usersService.activar2FA(targetEmail);
        return ResponseEntity.ok(qrUrl);
    }

    @PostMapping({"/verify2FACode", "/verify2facode", "/verify2FA", "/verify2fa", "/confirm2FaCode"})
    public ResponseEntity<Void> verify2FACode(@Valid @RequestBody Verify2FARequest body) {
        usersService.confirm2FaCode(body);
        return ResponseEntity.ok().build();
    }

    @org.springframework.web.bind.annotation.ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Void> functionalError() {
        return ResponseEntity.badRequest().build();
    }
}
