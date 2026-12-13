package com.orbit.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Configuration @Profile("production")
public class ProductionConfiguration {
    @Bean
    static BeanFactoryPostProcessor validateProduction(Environment env) {
        // Executed before datasource or services are instantiated.
        return factory -> validate(env);
    }

    public static void validate(Environment env) {
        require(env.getProperty("orbit.jwt.secret", "").getBytes(StandardCharsets.UTF_8).length >= 32,
            "JWT_SECRET must contain at least 32 bytes.");
        require(env.getProperty("spring.datasource.url", "").startsWith("jdbc:postgresql:"), "Production requires PostgreSQL.");
        require("validate".equals(env.getProperty("spring.jpa.hibernate.ddl-auto")), "Production requires schema validation.");
        require(!env.getProperty("orbit.demo.anonymous", Boolean.class, false)
            && !env.getProperty("orbit.demo.seed", Boolean.class, false), "Demo modes must be disabled in production.");
        String mailMode = env.getProperty("orbit.mail.mode", "resend");
        require("resend".equals(mailMode) || "disabled".equals(mailMode),
            "Production email mode must be resend, or explicitly disabled for a demo.");
        if ("resend".equals(mailMode)) {
            require(!env.getProperty("orbit.mail.api-key", "").isBlank() && !env.getProperty("orbit.mail.from", "").isBlank(),
                "MAIL_API_KEY and MAIL_FROM are required.");
        }
        require(!env.getProperty("orbit.cors.allowed-origins", "").contains("*"), "Production CORS requires explicit origins.");
        String google = env.getProperty("orbit.google.client-id", "");
        if (!google.isBlank()) {
            require(!env.getProperty("orbit.google.client-secret", "").isBlank(), "GOOGLE_CLIENT_SECRET is required when Google is enabled.");
            require(env.getProperty("orbit.google.redirect-uri", "").startsWith("https://"), "Google redirect must use HTTPS.");
        }
        if (env.getProperty("orbit.google.calendar-enabled", Boolean.class, false)) {
            require(!google.isBlank(), "Google OAuth is required for Calendar.");
            try {
                require(Base64.getDecoder().decode(env.getProperty("orbit.google.encryption-key", "")).length == 32,
                    "Google Calendar requires a stable 32-byte base64 encryption key.");
            } catch (IllegalArgumentException invalid) { throw new IllegalStateException("Google Calendar encryption key is invalid."); }
        }
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
