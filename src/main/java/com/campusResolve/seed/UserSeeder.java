package com.campusResolve.seed;

import com.campusResolve.entity.User;
import com.campusResolve.enums.Role;
import com.campusResolve.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class UserSeeder implements CommandLineRunner {

    private static final String TEST_PASSWORD = "Password@123";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return; // already seeded
        }
        add("Test Student", "student@campus.test", Role.USER);
        add("Test Faculty", "faculty@campus.test", Role.USER);
        add("Test Staff", "staff@campus.test", Role.USER);
        add("Test Supervisor", "supervisor@campus.test", Role.SUPERVISOR);
        add("Campus Admin", "admin@campus.test", Role.ADMIN);
        add("Super Admin", "superadmin@campus.test", Role.SUPER_ADMIN);
    }

    private void add(String name, String email, Role role) {
        User user = new User(name, email, passwordEncoder.encode(TEST_PASSWORD), role);
        user.setEmailVerified(true);
        userRepository.save(user);
    }
}