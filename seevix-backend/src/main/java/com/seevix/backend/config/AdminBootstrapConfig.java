
package com.seevix.backend.config;

import com.seevix.backend.entity.User;
import com.seevix.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrapConfig {

    @Bean
    CommandLineRunner createInitialAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${seevix.admin.name:SEEVIX Administrator}") String name,
            @Value("${seevix.admin.email:}") String email,
            @Value("${seevix.admin.phone:}") String phone,
            @Value("${seevix.admin.password:}") String password) {

        return args -> {

            if (email.isBlank() || password.isBlank()) {
                System.out.println(
                    "SEEVIX admin setup skipped: credentials not configured."
                );
                return;
            }

            String adminEmail = email.trim().toLowerCase();

            User admin = userRepository.findByEmail(adminEmail)
                .orElse(null);

            if (admin == null) {
                admin = new User();
                admin.setEmail(adminEmail);
                admin.setRole(User.Role.ADMIN);

                System.out.println("Creating initial SEEVIX admin account.");

            } else {
                System.out.println("Updating existing SEEVIX admin account.");
            }

            admin.setFullName(name);
            admin.setPhone(phone);
            admin.setRole(User.Role.ADMIN);
            admin.setPassword(passwordEncoder.encode(password));

            userRepository.save(admin);

            System.out.println("SEEVIX admin account configured successfully.");
        };
    }
}
