package com.orbit.service.impl;

import com.orbit.exception.EmailUnavailableException;
import com.orbit.service.PasswordResetCodeSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Explicit demo opt-in: never generate, log or pretend to deliver a verification code. */
@Service
@ConditionalOnProperty(name = "orbit.mail.mode", havingValue = "disabled")
public class DisabledPasswordResetCodeSender implements PasswordResetCodeSender {
    public void requireAvailable() { throw new EmailUnavailableException(); }
    public void send(String email, String code, String purpose) { requireAvailable(); }
}
