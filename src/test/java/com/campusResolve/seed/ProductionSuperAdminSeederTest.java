package com.campusResolve.seed;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductionSuperAdminSeederTest {

    @Test
    void createsFirstSuperAdminFromConfiguredCredentials() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(userRepository.countByRoleAndAccountStatus(Role.SUPER_ADMIN, AccountStatus.ACTIVE)).thenReturn(0L);
        when(userRepository.findByEmail("owner@example.edu")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("A-strong-password-123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ProductionSuperAdminSeeder seeder = new ProductionSuperAdminSeeder(
                userRepository, passwordEncoder, "Owner@Example.edu", "A-strong-password-123");

        seeder.run();

        var userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User created = userCaptor.getValue();
        assertEquals("owner@example.edu", created.getEmail());
        assertEquals(Role.SUPER_ADMIN, created.getRole());
        assertEquals("bcrypt-hash", created.getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(created.isEmailVerified());
    }

    @Test
    void doesNotSeedWithoutConfiguredCredentials() {
        UserRepository userRepository = mock(UserRepository.class);
        ProductionSuperAdminSeeder seeder = new ProductionSuperAdminSeeder(
                userRepository, mock(PasswordEncoder.class), "", "");

        seeder.run();

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void refusesToReassignAnExistingAccountAsSuperAdmin() {
        UserRepository userRepository = mock(UserRepository.class);
        when(userRepository.countByRoleAndAccountStatus(Role.SUPER_ADMIN, AccountStatus.ACTIVE)).thenReturn(0L);
        when(userRepository.findByEmail("owner@example.edu"))
                .thenReturn(Optional.of(new User("Existing", "owner@example.edu", "hash", Role.USER)));
        ProductionSuperAdminSeeder seeder = new ProductionSuperAdminSeeder(
                userRepository, mock(PasswordEncoder.class), "owner@example.edu", "A-strong-password-123");

        assertThrows(IllegalStateException.class, seeder::run);
        verify(userRepository, never()).save(any(User.class));
    }
}
