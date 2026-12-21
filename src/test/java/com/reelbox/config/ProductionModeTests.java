package com.reelbox.config;

import com.reelbox.ReelBoxApplication;
import com.reelbox.domain.Role;
import com.reelbox.repo.MovieRepository;
import com.reelbox.repo.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Starts the real application with the "prod" profile. */
class ProductionModeTests {

    private static final String GOOD_SECRET = "x".repeat(48);

    /** Starts the app in prod mode; settings are passed as command-line arguments so they override everything. */
    private static ConfigurableApplicationContext startProd(String db, String... props) {
        String[] base = {
                "--spring.profiles.active=prod",
                "--server.port=0",
                "--spring.datasource.url=jdbc:h2:mem:" + db + ";DB_CLOSE_DELAY=-1",
        };
        String[] all = new String[base.length + props.length];
        System.arraycopy(base, 0, all, 0, base.length);
        for (int i = 0; i < props.length; i++) all[base.length + i] = "--" + props[i];
        return new SpringApplicationBuilder(ReelBoxApplication.class).run(all);
    }

    @Test
    void guardListsEveryProblem() {
        assertThat(ProductionGuard.problems(ProductionGuard.DEV_SECRET, true)).hasSize(2);
        assertThat(ProductionGuard.problems("too-short", false)).hasSize(1);
        assertThat(ProductionGuard.problems(GOOD_SECRET, false)).isEmpty();
    }

    @Test
    void refusesToStartWithTheDevelopmentSecret() {
        assertThatThrownBy(() -> startProd("prod-bad").close())
                .hasStackTraceContaining("Refusing to start in production")
                .hasStackTraceContaining("SECRET_KEY");
    }

    @Test
    void refusesToCreateAnAdminWithAWeakPassword() {
        assertThatThrownBy(() -> startProd("prod-weak", "reelbox.secret-key=" + GOOD_SECRET,
                "reelbox.admin.email=boss@example.com", "reelbox.admin.password=short").close())
                .hasStackTraceContaining("ADMIN_PASSWORD must be at least 12 characters");
    }

    @Test
    void startsWithoutDemoAccountsAndCreatesTheConfiguredAdmin() {
        try (ConfigurableApplicationContext ctx = startProd("prod-good",
                "reelbox.secret-key=" + GOOD_SECRET,
                "reelbox.admin.email=Boss@Example.com",
                "reelbox.admin.password=a-long-admin-password")) {
            UserRepository users = ctx.getBean(UserRepository.class);
            assertThat(users.findByEmailIgnoreCase("admin@example.com")).isEmpty();   // no demo accounts
            assertThat(users.findByEmailIgnoreCase("jane@example.com")).isEmpty();
            assertThat(users.findByEmailIgnoreCase("boss@example.com")).get()
                    .satisfies(u -> assertThat(u.getRole()).isEqualTo(Role.ADMIN));
            assertThat(users.count()).isEqualTo(1);
            assertThat(ctx.getBean(MovieRepository.class).count()).isEqualTo(22);    // catalog still loads
            assertThat(ctx.getEnvironment().getProperty("server.servlet.session.cookie.secure")).isEqualTo("true");
        }
    }
}
