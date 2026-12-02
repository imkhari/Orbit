package com.orbit.service.impl;

import com.orbit.service.PasswordResetCodeSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.Duration;
import java.util.Map;

@Service
@ConditionalOnProperty(name = "orbit.mail.mode", havingValue = "resend", matchIfMissing = true)
public class EmailPasswordResetCodeSender implements PasswordResetCodeSender {
    private final RestClient http;
    private final String key;
    private final String from;
    public EmailPasswordResetCodeSender(@Value("${orbit.mail.api-key:}") String key,
                                      @Value("${orbit.mail.from:}") String from) {
        this.key = key;
        this.from = from;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        http = RestClient.builder().requestFactory(factory).baseUrl("https://api.resend.com").build();
    }
    public void send(String email, String code, String purpose) {
        if (key.isBlank() || from.isBlank()) throw new IllegalStateException("Email delivery is not configured.");
        http.post().uri("/emails").header("Authorization", "Bearer " + key).header("User-Agent", "Orbit/1.0")
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("from", from, "to", java.util.List.of(email), "subject", "Orbit account verification",
                "text", "Orbit: " + purpose + "\nVerification code (valid for 10 minutes, one use): " + code
                    + "\nIf you did not request this, you can ignore this email."))
            .retrieve().toBodilessEntity();
    }
}
