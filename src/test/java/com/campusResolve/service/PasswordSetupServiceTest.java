package com.campusResolve.service;

import com.campusResolve.entity.PasswordSetupOtp;
import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.PasswordSetupOtpRepository;
import com.campusResolve.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;
import static org.mockito.ArgumentMatchers.eq;

class PasswordSetupServiceTest {

    private UserRepository userRepository;
    private PasswordSetupOtpRepository otpRepository;
    private PasswordEncoder passwordEncoder;
    private PasswordSetupEmailSender emailSender;
    private PasswordSetupService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        otpRepository = mock(PasswordSetupOtpRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailSender = mock(PasswordSetupEmailSender.class);
        service = new PasswordSetupService(userRepository, otpRepository, passwordEncoder, emailSender);
        when(passwordEncoder.encode(anyString())).thenAnswer(invocation ->
                "encoded:" + invocation.getArgument(0, String.class));
        when(passwordEncoder.matches(anyString(), anyString())).thenAnswer(invocation ->
                invocation.getArgument(1, String.class)
                        .equals("encoded:" + invocation.getArgument(0, String.class)));
    }

    @Test
    void setupOtpIsHashedAndSuccessfulVerificationSetsPasswordOnce() {
        User user = eligibleUser();
        when(userRepository.findByEmailForUpdate("student@example.test")).thenReturn(Optional.of(user));
        when(otpRepository.findByUserIdForUpdate(11L)).thenReturn(Optional.empty());

        service.requestCode(" Student@Example.Test ");

        ArgumentCaptor<PasswordSetupOtp> challengeCaptor = ArgumentCaptor.forClass(PasswordSetupOtp.class);
        verify(otpRepository).save(challengeCaptor.capture());
        PasswordSetupOtp challenge = challengeCaptor.getValue();
        var otpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendCode(eq("student@example.test"), otpCaptor.capture());
        String deliveredCode = otpCaptor.getValue();

        assertTrue(deliveredCode.matches("\\d{6}"));
        assertEquals("encoded:" + deliveredCode, challenge.getCodeHash());
        assertTrue(challenge.getExpiresAt().isAfter(Instant.now()));

        when(otpRepository.findByUserIdForUpdate(11L)).thenReturn(Optional.of(challenge));
        assertTrue(service.completeSetup("student@example.test", deliveredCode, "A-strong-password-123"));
        assertEquals("encoded:A-strong-password-123", user.getPasswordHash());
        assertTrue(user.isEmailVerified());
        verify(otpRepository).delete(challenge);

        when(userRepository.findByEmailForUpdate("student@example.test")).thenReturn(Optional.of(user));
        assertFalse(service.completeSetup("student@example.test", deliveredCode, "Another-password-123"));
    }

    @Test
    void incorrectOtpConsumesAnAttemptAndIsNotAccepted() {
        User user = eligibleUser();
        PasswordSetupOtp challenge = new PasswordSetupOtp(
                user, "encoded:123456", Instant.now().plusSeconds(300),
                Instant.now(), Instant.now(), 1);
        when(userRepository.findByEmailForUpdate("student@example.test")).thenReturn(Optional.of(user));
        when(otpRepository.findByUserIdForUpdate(11L)).thenReturn(Optional.of(challenge));

        assertFalse(service.completeSetup("student@example.test", "000000", "A-strong-password-123"));
        assertEquals(1, challenge.getFailedAttempts());
        verify(otpRepository).save(challenge);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void unknownEmailReceivesNoOtpButRequestCanUseSameGenericResponse() {
        when(userRepository.findByEmailForUpdate("unknown@example.test")).thenReturn(Optional.empty());

        service.requestCode("unknown@example.test");

        verify(emailSender, never()).sendCode(anyString(), anyString());
        verify(otpRepository, never()).save(any(PasswordSetupOtp.class));
    }

    private User eligibleUser() {
        User user = mock(User.class);
        AtomicBoolean verified = new AtomicBoolean(false);
        AtomicReference<String> passwordHash = new AtomicReference<>();
        lenient().when(user.getId()).thenReturn(11L);
        lenient().when(user.getRole()).thenReturn(Role.USER);
        lenient().when(user.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);
        lenient().when(user.isEmailVerified()).thenAnswer(invocation -> verified.get());
        lenient().when(user.getPasswordHash()).thenAnswer(invocation -> passwordHash.get());
        org.mockito.Mockito.doAnswer(invocation -> {
            verified.set(invocation.getArgument(0, Boolean.class));
            return null;
        }).when(user).setEmailVerified(any(Boolean.class));
        org.mockito.Mockito.doAnswer(invocation -> {
            passwordHash.set(invocation.getArgument(0, String.class));
            return null;
        }).when(user).setPasswordHash(anyString());
        return user;
    }
}
