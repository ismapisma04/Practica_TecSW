package edu.uclm.esi.tysweb.beusu.services;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class DevEmailInbox {

    private final Map<String, DevEmail> messages = new ConcurrentHashMap<>();

    public void confirmation(String email, String token) {
        messages.put(email, new DevEmail("confirmación", token));
    }

    public void passwordReset(String email, String token) {
        messages.put(email, new DevEmail("recuperación", token));
    }

    public DevEmail find(String email) {
        return messages.get(email);
    }

    public record DevEmail(String type, String token) {
    }
}
