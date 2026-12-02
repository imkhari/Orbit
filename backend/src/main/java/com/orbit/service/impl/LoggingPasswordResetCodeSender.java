package com.orbit.service.impl;

import com.orbit.service.PasswordResetCodeSender;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Explicit opt-in only. Never available in production. */
@Service @Slf4j @Profile("!production & (development | sqlite | test)")
@ConditionalOnProperty(name = "orbit.mail.mode", havingValue = "development")
public class LoggingPasswordResetCodeSender implements PasswordResetCodeSender {
    public void send(String email, String code, String purpose) {
        log.info("LOCAL DEVELOPMENT {} code: {}", purpose, code);
    }
}
