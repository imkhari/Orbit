package com.orbit.service;

import com.orbit.dto.response.*;
import com.orbit.entity.*;
import com.orbit.repository.*;
import com.orbit.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthSessionService {
    private final RefreshTokenRepository sessions;
    private final UserRepository users;
    private final JwtTokenProvider tokens;
    @Value("${orbit.jwt.refresh-token-expiration-ms:604800000}") private long refreshLifetime;

    @Transactional
    public AuthResponse issue(User user) {
        var session = new RefreshToken();
        session.setId(UUID.randomUUID());
        session.setUserId(user.getId());
        session.setExpiresAt(Instant.now().plusMillis(refreshLifetime));
        String refresh = randomToken();
        session.setTokenHash(hash(refresh));
        sessions.save(session);
        return response(user, session.getId(), session.getId() + "." + refresh);
    }

    @Transactional
    public AuthResponse refresh(String raw) {
        try {
            String[] parts = raw.split("\\.", -1);
            if (parts.length != 2) throw invalid();
            UUID id = UUID.fromString(parts[0]);
            var session = sessions.findById(id).orElseThrow(AuthSessionService::invalid);
            var user = users.lockById(session.getUserId()).orElseThrow(AuthSessionService::invalid);
            String next = randomToken();
            if (sessions.rotate(id, hash(parts[1]), hash(next), Instant.now()) != 1) throw invalid();
            return response(user, id, id + "." + next);
        } catch (IllegalArgumentException error) {
            throw invalid();
        }
    }

    public Optional<User> authenticate(String access) {
        return tokens.accessSession(access).filter(claim -> sessions.existsByIdAndUserIdAndExpiresAtAfter(
            claim.sessionId(), claim.userId(), Instant.now())).flatMap(claim -> users.findById(claim.userId()));
    }

    @Transactional
    public void logout(String access, UUID owner) {
        tokens.accessSession(access).filter(claim -> claim.userId().equals(owner))
            .ifPresent(claim -> sessions.deleteById(claim.sessionId()));
    }

    @Transactional
    public void revokeAll(UUID userId) { sessions.revokeAll(userId); }

    private AuthResponse response(User user, UUID session, String refresh) {
        return AuthResponse.of(tokens.generateAccessToken(user, session), refresh,
            tokens.getAccessTokenExpirationSeconds(), UserResponse.fromEntity(user));
    }

    public static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    public static String randomToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static BadCredentialsException invalid() {
        return new BadCredentialsException("Phiên đăng nhập đã hết hạn. Hãy đăng nhập lại.");
    }
}
