package com.orbit.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class GoogleClient {
    public static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.app.created";
    private static final String CALENDAR = "https://www.googleapis.com/calendar/v3";
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String encryptionKey;
    private final RestClient http;
    private final boolean calendarEnabled;

    public GoogleClient(@Value("${orbit.google.client-id:}") String clientId,
                        @Value("${orbit.google.client-secret:}") String clientSecret,
                        @Value("${orbit.google.redirect-uri:}") String redirectUri,
                        @Value("${orbit.google.encryption-key:}") String encryptionKey,
                        @Value("${orbit.google.calendar-enabled:true}") boolean calendarEnabled) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.encryptionKey = encryptionKey;
        this.calendarEnabled = calendarEnabled;
        var factory = new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(8));
        http = RestClient.builder().requestFactory(factory).build();
    }

    public boolean ready(boolean calendar) {
        if (calendar && !calendarEnabled) return false;
        if (clientId.isBlank() || clientSecret.isBlank() || redirectUri.isBlank()) return false;
        URI uri;
        try {
            uri = URI.create(redirectUri);
            if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                || !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())
                && ("localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost())))) return false;
            return !calendar || Base64.getDecoder().decode(encryptionKey).length == 32;
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    public String authorizationUrl(String state, String verifier, boolean calendar) {
        var url = UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
            .queryParam("client_id", "{client}").queryParam("redirect_uri", "{redirect}")
            .queryParam("response_type", "code").queryParam("scope", "{scope}")
            .queryParam("state", state).queryParam("code_challenge", challenge(verifier))
            .queryParam("code_challenge_method", "S256");
        if (calendar) url.queryParam("access_type", "offline").queryParam("prompt", "consent");
        else url.queryParam("prompt", "select_account");
        return url.encode().buildAndExpand(clientId, redirectUri,
            "openid email profile" + (calendar ? " " + CALENDAR_SCOPE : "")).toUriString();
    }

    private String challenge(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (java.security.GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public JsonNode exchange(String code, String verifier) {
        return token(Map.of("grant_type", "authorization_code", "code", code,
            "redirect_uri", redirectUri, "code_verifier", verifier));
    }

    public JsonNode refresh(String token) {
        return token(Map.of("grant_type", "refresh_token", "refresh_token", token));
    }

    private JsonNode token(Map<String, String> fields) {
        var form = new LinkedMultiValueMap<String, String>();
        fields.forEach(form::add);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        return http.post().uri("https://oauth2.googleapis.com/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form).retrieve().body(JsonNode.class);
    }

    public JsonNode profile(String accessToken) {
        return http.get().uri("https://openidconnect.googleapis.com/v1/userinfo")
            .headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(JsonNode.class);
    }

    public String createCalendar(String accessToken) {
        return http.post().uri(CALENDAR + "/calendars").headers(headers -> headers.setBearerAuth(accessToken))
            .body(Map.of("summary", "Orbit Tasks")).retrieve().body(JsonNode.class).path("id").asText();
    }

    public JsonNode events(String accessToken, String calendarId, String page) {
        return http.get().uri(CALENDAR, builder -> {
            builder.pathSegment("calendars", calendarId, "events").queryParam("maxResults", 250).queryParam("showDeleted", true);
            if (page != null) builder.queryParam("pageToken", page);
            return builder.build();
        }).headers(headers -> headers.setBearerAuth(accessToken)).retrieve().body(JsonNode.class);
    }

    public void writeEvent(String accessToken, String calendarId, String eventId, String etag, Map<String, Object> event) {
        var request = etag == null
            ? http.post().uri(CALENDAR, builder -> builder.pathSegment("calendars", calendarId, "events").build())
            : http.patch().uri(CALENDAR, builder -> builder.pathSegment("calendars", calendarId, "events", eventId).build());
        request.headers(headers -> {
            headers.setBearerAuth(accessToken);
            if (etag != null) headers.setIfMatch(etag);
        }).body(event).retrieve().toBodilessEntity();
    }

    public void deleteEvent(String accessToken, String calendarId, String eventId, String etag) {
        try {
            http.delete().uri(CALENDAR, builder -> builder.pathSegment("calendars", calendarId, "events", eventId).build())
                .headers(headers -> {
                    headers.setBearerAuth(accessToken);
                    headers.setIfMatch(etag);
                }).retrieve().toBodilessEntity();
        } catch (RestClientResponseException error) {
            HttpStatusCode status = error.getStatusCode();
            if (status.value() != 404 && status.value() != 410 && status.value() != 409 && status.value() != 412) {
                throw error;
            }
        }
    }

    public String encrypt(String token) {
        byte[] iv = new byte[12];
        new java.security.SecureRandom().nextBytes(iv);
        byte[] encrypted = crypt(Cipher.ENCRYPT_MODE, iv, token.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(java.nio.ByteBuffer.allocate(iv.length + encrypted.length)
            .put(iv).put(encrypted).array());
    }

    public String decrypt(String text) {
        byte[] combined = Base64.getDecoder().decode(text);
        return new String(crypt(Cipher.DECRYPT_MODE, java.util.Arrays.copyOfRange(combined, 0, 12),
            java.util.Arrays.copyOfRange(combined, 12, combined.length)), StandardCharsets.UTF_8);
    }

    private byte[] crypt(int mode, byte[] iv, byte[] input) {
        try {
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(Base64.getDecoder().decode(encryptionKey), "AES"),
                new GCMParameterSpec(128, iv));
            return cipher.doFinal(input);
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("Google Calendar credential could not be read", e);
        }
    }
}
