package com.ledgerpay.config;

import com.ledgerpay.entity.Role;
import com.ledgerpay.entity.User;
import com.ledgerpay.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Runs once at startup: creates the first ADMIN (ADMIN can never self-register)
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);
    private static final String ADMIN_UPI = "admin@ledgerpay";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String name;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       @Value("${app.admin.name}") String name,
                       @Value("${app.admin.email}") String email,
                       @Value("${app.admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.name = name;
        this.email = email.trim().toLowerCase();
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD not set: no admin user created");
            return;
        }
        if (userRepository.existsByEmail(email)) {
            log.info("Admin user already exists");
            return;
        }
        if (password.length() < 8) {
            log.warn("ADMIN_PASSWORD is shorter than 8 characters: no admin user created");
            return;
        }
        if (userRepository.existsByUpiId(ADMIN_UPI)) {
            log.error("UPI ID {} is already taken: no admin user created", ADMIN_UPI);
            return;
        }

        User admin = new User(name, email, passwordEncoder.encode(password), Role.ADMIN, ADMIN_UPI);
        userRepository.save(admin);
        log.info("Admin user created: id={}", admin.getId());     // never log the password
    }
}
