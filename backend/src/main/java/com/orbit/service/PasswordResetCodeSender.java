package com.orbit.service;
public interface PasswordResetCodeSender {
    default void requireAvailable() {}
    void send(String email, String code, String purpose);
}
