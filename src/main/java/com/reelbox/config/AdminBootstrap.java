package com.reelbox.config;

import com.reelbox.domain.Role;
import com.reelbox.domain.User;
import com.reelbox.repo.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first admin account from ADMIN_EMAIL and ADMIN_PASSWORD, or promotes an existing user with that
 * email to admin. An existing user's password is never changed. Runs after the sample data is loaded.
 */
@Component
@Order(10)
public class AdminBootstrap implements ApplicationRunner {

    static final int MIN_PASSWORD_LENGTH = 12;

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository users, PasswordEncoder encoder,
                          @Value("${reelbox.admin.email:}") String email,
                          @Value("${reelbox.admin.password:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.email = email == null ? "" : email.strip().toLowerCase();
        this.password = password == null ? "" : password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!email.isEmpty()) {
            users.findByEmailIgnoreCase(email).ifPresentOrElse(u -> {
                if (u.getRole() != Role.ADMIN || !u.isActive()) {
                    u.setRole(Role.ADMIN);
                    u.setActive(true);
                    log.info("{} promoted to admin.", email);
                }
            }, () -> {
                if (password.length() < MIN_PASSWORD_LENGTH) {
                    throw new IllegalStateException("ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH
                            + " characters to create the admin account " + email + ".");
                }
                User admin = new User(email, "Site", "Admin", Role.ADMIN);
                admin.setPasswordHash(encoder.encode(password));
                users.save(admin);
                log.info("Admin account {} created.", email);
            });
        }
        if (users.countByRole(Role.ADMIN) == 0) {
            log.warn("There is no admin account. Set ADMIN_EMAIL and ADMIN_PASSWORD and restart to create one.");
        }
    }
}
