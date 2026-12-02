package com.orbit.service;
public interface PasswordResetCodeSender {
    void send(String email, String code, String purpose);
}
