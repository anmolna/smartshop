package com.shopsmart.config;

import com.shopsmart.user.Role;
import com.shopsmart.user.User;
import com.shopsmart.user.UserRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from environment variables. */
@Component
public class AdminSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, PasswordEncoder passwords,
                       @Value("${app.admin-email}") String email,
                       @Value("${app.admin-password}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.email = email.toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && password.length() >= 12 && users.findByEmail(email).isEmpty()) {
            users.save(new User(email, "Admin", passwords.encode(password), Role.ADMIN));
        }
    }
}
