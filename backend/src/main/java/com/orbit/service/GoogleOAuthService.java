package com.orbit.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dto.response.AuthResponse;
import com.orbit.exception.RegistrationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GoogleOAuthService {
    public enum Purpose { SIGN_IN, LINK, CALENDAR }
    public record Start(String authorizationUrl, String ticket) {}
    public record Result(boolean pending, AuthResponse auth) {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private final GoogleClient google;
    private final GoogleIdentityService identity;
    private final GoogleCalendarService calendar;
    private final Map<String, Attempt> tickets = new HashMap<>();
    private final Map<String, Attempt> states = new HashMap<>();

    private static class Attempt {
        final String state = random();
        final String verifier = random();
        final Instant expires = Instant.now().plusSeconds(300);
        final Purpose purpose;
        final UUID owner;
        Completion completion;

        Attempt(Purpose purpose, UUID owner) {
            this.purpose = purpose;
            this.owner = owner;
        }
    }

    private record Completion(JsonNode profile, String refreshToken, String accessToken) {}

    public synchronized Start start(Purpose purpose, UUID owner) {
        if (!google.ready(purpose == Purpose.CALENDAR)) throw new RegistrationException("Google integration is not configured.");
        if ((purpose == Purpose.SIGN_IN) != (owner == null)) throw new IllegalArgumentException();
        tickets.values().removeIf(attempt -> !attempt.expires.isAfter(Instant.now()));
        states.values().removeIf(attempt -> !attempt.expires.isAfter(Instant.now()));
        if (tickets.size() >= 512) throw new RegistrationException("Too many Google requests. Try again in a few minutes.");
        var attempt = new Attempt(purpose, owner);
        String ticket = random();
        tickets.put(ticket, attempt);
        states.put(attempt.state, attempt);
        return new Start(google.authorizationUrl(attempt.state, attempt.verifier, purpose == Purpose.CALENDAR), ticket);
    }

    public void callback(String state, String code) {
        Attempt attempt;
        synchronized (this) {
            attempt = states.remove(state);
        }
        if (attempt == null || !attempt.expires.isAfter(Instant.now())) return;
        Completion result = new Completion(null, null, null);
        try {
            if (code == null || code.isBlank()) return;
            JsonNode token = google.exchange(code, attempt.verifier);
            String access = token.path("access_token").asText();
            JsonNode profile = google.profile(access);
            if (!profile.path("email_verified").asBoolean() || profile.path("sub").asText().isBlank()
                    || profile.path("email").asText().isBlank()) return;
            String refresh = token.path("refresh_token").asText();
            if (attempt.purpose == Purpose.CALENDAR && (refresh.isBlank()
                || !java.util.List.of(token.path("scope").asText().split(" ")).contains(GoogleClient.CALENDAR_SCOPE))) return;
            result = new Completion(profile, refresh, access);
        } catch (RuntimeException ignored) {
            // Provider details can include credentials. Report a generic failure to the app.
        } finally {
            synchronized (this) {
                attempt.completion = result;
            }
        }
    }

    public Result finish(String ticket, UUID owner) {
        Attempt attempt;
        synchronized (this) {
            attempt = tickets.get(ticket);
            if (attempt == null || !attempt.expires.isAfter(Instant.now())
                || !java.util.Objects.equals(attempt.owner, owner)) {
                throw new RegistrationException("Google request expired. Try again.");
            }
            if (attempt.completion == null) return new Result(true, null);
            tickets.remove(ticket);
        }
        var result = attempt.completion;
        if (result.profile == null) throw new RegistrationException("Google authorization was cancelled or could not be completed.");
        return switch (attempt.purpose) {
            case SIGN_IN -> new Result(false, identity.signIn(result.profile));
            case LINK -> { identity.link(owner, result.profile); yield new Result(false, null); }
            case CALENDAR -> {
                try {
                    calendar.connect(owner, result.profile.path("sub").asText(), result.accessToken, result.refreshToken);
                } catch (org.springframework.web.client.RestClientException failure) {
                    throw new RegistrationException("Google Calendar could not connect. Try again shortly.");
                }
                yield new Result(false, null);
            }
        };
    }

    private static String random() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
