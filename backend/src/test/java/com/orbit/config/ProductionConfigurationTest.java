package com.orbit.config;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import static org.assertj.core.api.Assertions.*;
class ProductionConfigurationTest {
    MockEnvironment valid() {
        return new MockEnvironment().withProperty("orbit.jwt.secret", "test-signing-key-32-bytes-minimum-only")
            .withProperty("spring.datasource.url", "jdbc:postgresql://localhost/test")
            .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
            .withProperty("orbit.mail.api-key", "test-provider-key").withProperty("orbit.mail.from", "Orbit <test@example.com>");
    }
    @Test void contextFailsBeforeDatasourceWhenSecretIsMissing() {
        try (var context = new AnnotationConfigApplicationContext()) {
            var env = valid().withProperty("orbit.jwt.secret", ""); env.setActiveProfiles("production");
            context.setEnvironment(env); context.register(ProductionConfiguration.class);
            assertThatThrownBy(context::refresh).hasMessageContaining("JWT_SECRET");
        }
    }
    @Test void rejectsDemoModeAndDevelopmentEmailAndUnsafeSchemaUpdate() {
        assertThatThrownBy(() -> ProductionConfiguration.validate(valid().withProperty("orbit.cors.allowed-origins", "*"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ProductionConfiguration.validate(valid().withProperty("orbit.demo.anonymous", "true"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ProductionConfiguration.validate(valid().withProperty("orbit.mail.mode", "development"))).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ProductionConfiguration.validate(valid().withProperty("spring.jpa.hibernate.ddl-auto", "update"))).isInstanceOf(IllegalStateException.class);
    }
    @Test void googleIsOptionalButCalendarNeedsStableEncryptionKey() {
        assertThatCode(() -> ProductionConfiguration.validate(valid())).doesNotThrowAnyException();
        var env = valid().withProperty("orbit.google.client-id", "test-client")
            .withProperty("orbit.google.client-secret", "test-secret").withProperty("orbit.google.redirect-uri", "https://example.com/callback")
            .withProperty("orbit.google.calendar-enabled", "true");
        assertThatThrownBy(() -> ProductionConfiguration.validate(env)).isInstanceOf(IllegalStateException.class);
        env.withProperty("orbit.google.encryption-key", java.util.Base64.getEncoder().encodeToString(new byte[32]));
        assertThatCode(() -> ProductionConfiguration.validate(env)).doesNotThrowAnyException();
    }
    @Test void demoCanExplicitlyDisableEmailButResendStillNeedsRealConfiguration() {
        var missingMail = valid().withProperty("orbit.mail.api-key", "").withProperty("orbit.mail.from", "");
        assertThatThrownBy(() -> ProductionConfiguration.validate(missingMail)).hasMessageContaining("MAIL_API_KEY");
        missingMail.withProperty("orbit.mail.mode", "disabled");
        assertThatCode(() -> ProductionConfiguration.validate(missingMail)).doesNotThrowAnyException();
        try (var context = new AnnotationConfigApplicationContext()) {
            missingMail.setActiveProfiles("production");
            context.setEnvironment(missingMail);
            context.register(com.orbit.service.impl.DisabledPasswordResetCodeSender.class,
                com.orbit.service.impl.LoggingPasswordResetCodeSender.class,
                com.orbit.service.impl.EmailPasswordResetCodeSender.class);
            context.refresh();
            assertThat(context.getBeansOfType(com.orbit.service.PasswordResetCodeSender.class)).hasSize(1);
            var sender = context.getBean(com.orbit.service.PasswordResetCodeSender.class);
            assertThatThrownBy(sender::requireAvailable).isInstanceOf(com.orbit.exception.EmailUnavailableException.class);
            assertThatThrownBy(() -> sender.send("fixture@example.test", "not-a-real-code", "RESET_PASSWORD"))
                .isInstanceOf(com.orbit.exception.EmailUnavailableException.class);
        }
    }
    @Test void localCodeLoggerIsNeverRegisteredWithProductionProfile() {
        try (var context = new AnnotationConfigApplicationContext()) {
            var env = new MockEnvironment().withProperty("orbit.mail.mode", "development");
            env.setActiveProfiles("production", "sqlite");
            context.setEnvironment(env);
            context.register(com.orbit.service.impl.LoggingPasswordResetCodeSender.class);
            context.refresh();
            assertThat(context.getBeansOfType(com.orbit.service.PasswordResetCodeSender.class)).isEmpty();
        }
    }
}
