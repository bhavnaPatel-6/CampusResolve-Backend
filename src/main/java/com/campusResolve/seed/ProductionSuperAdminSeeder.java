package com.campusResolve.seed;

import com.campusResolve.entity.User;
import com.campusResolve.enums.AccountStatus;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
@Profile("prod")
public class ProductionSuperAdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductionSuperAdminSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public ProductionSuperAdminSeeder(UserRepository userRepository,
                                      PasswordEncoder passwordEncoder,
                                      @Value("${app.bootstrap.super-admin-email:}") String email,
                                      @Value("${app.bootstrap.super-admin-password:}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.countByRoleAndAccountStatus(Role.SUPER_ADMIN, AccountStatus.ACTIVE) > 0) {
            return;
        }
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            log.warn("No active production Super Admin exists. Configure BOOTSTRAP_SUPER_ADMIN_EMAIL and "
                    + "BOOTSTRAP_SUPER_ADMIN_PASSWORD to create the first one.");
            return;
        }
        if (password.length() < 12 || password.length() > 72) {
            throw new IllegalStateException(
                    "BOOTSTRAP_SUPER_ADMIN_PASSWORD must contain 12 to 72 characters");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User existing = userRepository.findByEmail(normalizedEmail).orElse(null);
        if (existing != null) {
            throw new IllegalStateException(
                    "The bootstrap email already belongs to an account; refusing to change its role or password");
        }

        User superAdmin = new User("Production Super Admin", normalizedEmail,
                passwordEncoder.encode(password), Role.SUPER_ADMIN);
        superAdmin.setEmailVerified(true);
        userRepository.save(superAdmin);
        log.info("Created the first production Super Admin from environment configuration.");
    }
}
