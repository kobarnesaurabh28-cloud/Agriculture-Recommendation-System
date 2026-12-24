package com.agri;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

// locks a username for 15 minutes after 5 wrong passwords
@Component
public class LoginGuard {
    private record Tries(int count, Instant last) {}
    private final ConcurrentHashMap<String, Tries> failures = new ConcurrentHashMap<>();

    public boolean locked(String name) {
        Tries t = failures.get(name.toLowerCase());
        if (t == null) return false;
        if (t.last().plusSeconds(900).isBefore(Instant.now())) { failures.remove(name.toLowerCase()); return false; }
        return t.count() >= 5;
    }

    @EventListener
    public void failed(AuthenticationFailureBadCredentialsEvent e) {
        failures.merge(e.getAuthentication().getName().toLowerCase(), new Tries(1, Instant.now()),
                (old, one) -> new Tries(old.count() + 1, one.last()));
    }

    @EventListener
    public void succeeded(AuthenticationSuccessEvent e) { failures.remove(e.getAuthentication().getName().toLowerCase()); }
}
