package com.campusResolve.service;

public interface PasswordSetupEmailSender {
    void sendCode(String email, String code);
}
