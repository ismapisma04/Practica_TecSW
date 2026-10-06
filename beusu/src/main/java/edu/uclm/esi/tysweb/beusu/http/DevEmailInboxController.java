package edu.uclm.esi.tysweb.beusu.http;

import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.beusu.services.DevEmailInbox;

@RestController
@RequestMapping("/dev/email-inbox")
@CrossOrigin("*")
@ConditionalOnProperty(name = "app.email.enabled", havingValue = "false", matchIfMissing = true)
public class DevEmailInboxController {

    private final DevEmailInbox inbox;

    public DevEmailInboxController(DevEmailInbox inbox) {
        this.inbox = inbox;
    }

    @GetMapping
    public ResponseEntity<Map<String, String>> getLatest(@RequestParam String email) {
        DevEmailInbox.DevEmail emailMessage = inbox.find(email);
        if (emailMessage == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of("type", emailMessage.type(), "token", emailMessage.token()));
    }
}
