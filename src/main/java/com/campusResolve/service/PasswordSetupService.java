package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.entity.PasswordSetupOtp;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.PasswordSetupOtpRepository;
import com.campusResolve.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class PasswordSetupService {

    private static final Duration OTP_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final Duration SEND_WINDOW = Duration.ofHours(24);
    private static final int MAX_SENDS_PER_WINDOW = 5;
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordSetupOtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordSetupEmailSender emailSender;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordSetupService(UserRepository userRepository,
                                PasswordSetupOtpRepository otpRepository,
                                PasswordEncoder passwordEncoder,
                                PasswordSetupEmailSender emailSender) {
        this.userRepository = userRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
    }

    @Transactional
    public void requestCode(String emailAddress) {
        String email = normalizeEmail(emailAddress);
        User user = userRepository.findByEmailForUpdate(email).orElse(null);
        if (!isEligibleForSetup(user)) {
            return;
        }

        Instant now = Instant.now();
        PasswordSetupOtp challenge = otpRepository.findByUserIdForUpdate(user.getId()).orElse(null);
        Instant windowStartedAt = challenge == null ? now : challenge.getSendWindowStartedAt();
        int sendsInWindow = challenge == null ? 0 : challenge.getSendsInWindow();
        if (windowStartedAt == null || !now.isBefore(windowStartedAt.plus(SEND_WINDOW))) {
            windowStartedAt = now;
            sendsInWindow = 0;
        }

        if (challenge != null && now.isBefore(challenge.getLastSentAt().plus(RESEND_COOLDOWN))) {
            return;
        }
        if (sendsInWindow >= MAX_SENDS_PER_WINDOW) {
            return;
        }

        String code = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
        String codeHash = passwordEncoder.encode(code);
        int updatedSendCount = sendsInWindow + 1;
        if (challenge == null) {
            challenge = new PasswordSetupOtp(user, codeHash, now.plus(OTP_TTL),
                    now, windowStartedAt, updatedSendCount);
        } else {
            challenge.replaceCode(codeHash, now.plus(OTP_TTL), now, windowStartedAt, updatedSendCount);
        }
        otpRepository.save(challenge);
        emailSender.sendCode(email, code);
    }

    @Transactional
    public boolean completeSetup(String emailAddress, String code, String newPassword) {
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw AppException.badRequest("PASSWORD_TOO_LONG",
                    "Password must not exceed 72 UTF-8 bytes");
        }
        String email = normalizeEmail(emailAddress);
        User user = userRepository.findByEmailForUpdate(email).orElse(null);
        if (!isEligibleForSetup(user)) {
            return false;
        }

        PasswordSetupOtp challenge = otpRepository.findByUserIdForUpdate(user.getId()).orElse(null);
        Instant now = Instant.now();
        if (challenge == null
                || !challenge.getExpiresAt().isAfter(now)
                || challenge.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            return false;
        }

        if (!passwordEncoder.matches(code, challenge.getCodeHash())) {
            challenge.incrementFailedAttempts();
            otpRepository.save(challenge);
            return false;
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setEmailVerified(true);
        userRepository.save(user);
        otpRepository.delete(challenge);
        return true;
    }

    private boolean isEligibleForSetup(User user) {
        return user != null
                && user.getRole() == Role.USER
                && user.getAccountStatus() == AccountStatus.ACTIVE
                && !user.isEmailVerified();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
