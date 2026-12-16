package edu.uclm.esi.tysweb.beusu.payments;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.ConfirmRequest;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.ConfirmResponse;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PaymentsConfig;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PrepayRequest;
import edu.uclm.esi.tysweb.beusu.dto.PagoDtos.PrepayResponse;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.security.Tokens;
import edu.uclm.esi.tysweb.beusu.services.UsersService;

/**
 * PaymentsController del anexo 11.3. Todas las operaciones exigen sesión: el token
 * llega en "Authorization: Bearer ..." (o, por compatibilidad, en la cabecera
 * "sessionToken" o la cookie).
 */
@RestController
@RequestMapping("/payments")
public class PaymentsController {

    private final PaymentsService service;
    private final UsersService usersService;

    public PaymentsController(PaymentsService service, UsersService usersService) {
        this.service = service;
        this.usersService = usersService;
    }

    @GetMapping("/config")
    public PaymentsConfig config() {
        return service.config();
    }

    @PostMapping("/prepay")
    public PrepayResponse prepay(@RequestBody PrepayRequest body,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String header,
            @CookieValue(name = "sessionToken", required = false) String cookie) {
        return service.prepay(usuario(authorization, header, cookie), body);
    }

    @PostMapping("/confirm")
    public ConfirmResponse confirm(@RequestBody ConfirmRequest body,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = "sessionToken", required = false) String header,
            @CookieValue(name = "sessionToken", required = false) String cookie) {
        return service.confirm(usuario(authorization, header, cookie), body.pagoId());
    }

    private User usuario(String authorization, String header, String cookie) {
        return usersService.validateSession(Tokens.firstNonBlank(Tokens.bearer(authorization), header, cookie));
    }
}
