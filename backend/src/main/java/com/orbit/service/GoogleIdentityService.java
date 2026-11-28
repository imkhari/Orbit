package com.orbit.service;

import java.util.Locale;
import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.orbit.dto.response.AuthResponse;
import com.orbit.dto.response.UserResponse;
import com.orbit.entity.User;
import com.orbit.exception.RegistrationException;
import com.orbit.repository.UserRepository;
import com.orbit.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoogleIdentityService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtTokenProvider tokens;

    @Transactional
    public AuthResponse signIn(JsonNode profile) {
        String subject = profile.path("sub").asText();
        String email = profile.path("email").asText().strip().toLowerCase(Locale.ROOT);
        var user = users.findByGoogleSubject(subject).orElseGet(() -> {
            if (users.existsByEmail(email) || "demo@orbit.app".equals(email)) {
                throw new RegistrationException("Email already in Orbit. Sign in with your password and link Google in Settings.");
            }
            String name = profile.path("name").asText(email).strip();
            if (name.isBlank()) name = email;
            return users.save(User.builder().email(email).googleSubject(subject)
                .displayName(name.codePoints().limit(50).collect(StringBuilder::new,
                    StringBuilder::appendCodePoint, StringBuilder::append).toString())
                .passwordHash(passwords.encode(UUID.randomUUID().toString())).build());
        });
        return AuthResponse.of(tokens.generateAccessToken(user), tokens.generateRefreshToken(user),
            tokens.getAccessTokenExpirationSeconds(), UserResponse.fromEntity(user));
    }

    @Transactional
    public void link(UUID owner, JsonNode profile) {
        String subject = profile.path("sub").asText();
        var user = users.findById(owner).orElseThrow(IllegalArgumentException::new);
        if ((user.getGoogleSubject() != null && !subject.equals(user.getGoogleSubject()))
            || !user.getEmail().equalsIgnoreCase(profile.path("email").asText())
            || users.findByGoogleSubject(subject).filter(other -> !other.getId().equals(owner)).isPresent()) {
            throw new RegistrationException("Choose the Google account that matches your Orbit email.");
        }
        user.setGoogleSubject(subject);
    }
}
