package com.reelbox.config;

import com.reelbox.ReelBoxApplication;
import com.reelbox.repo.MovieRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Starts the real application to check that Flyway builds, upgrades and protects the schema. */
class DatabaseMigrationTests {

    private static String url(String db) {
        return "jdbc:h2:mem:" + db + ";DB_CLOSE_DELAY=-1";
    }

    private static ConfigurableApplicationContext start(String db) {
        return new SpringApplicationBuilder(ReelBoxApplication.class)
                .run("--server.port=0", "--spring.datasource.url=" + url(db));
    }

    private static JdbcTemplate jdbc(ConfigurableApplicationContext ctx) {
        return ctx.getBean(JdbcTemplate.class);
    }

    @Test
    void createsTheSchemaOnAnEmptyDatabase() {
        try (ConfigurableApplicationContext ctx = start("migrate-fresh")) {
            List<Map<String, Object>> history = jdbc(ctx).queryForList(
                    "select \"version\", \"type\", \"success\" from \"flyway_schema_history\" where \"version\" is not null order by \"installed_rank\"");
            assertThat(history).singleElement().satisfies(row -> {
                assertThat(row.get("version")).isEqualTo("1");
                assertThat(row.get("type")).isEqualTo("SQL");
                assertThat(row.get("success")).isEqualTo(true);
            });
            assertThat(ctx.getBean(MovieRepository.class).count()).isEqualTo(22);
        }
    }

    @Test
    void adoptsADatabaseCreatedBeforeFlyway() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(url("migrate-legacy"), "sa", "");
        try (Connection c = ds.getConnection()) {
            ScriptUtils.executeSqlScript(c, new ClassPathResource("db/pre-flyway-schema.sql"));
        }
        try (ConfigurableApplicationContext ctx = start("migrate-legacy")) {
            // Marked as already at version 1 instead of trying to create the tables a second time.
            assertThat(jdbc(ctx).queryForObject(
                    "select \"type\" from \"flyway_schema_history\" where \"version\" = '1'", String.class))
                    .isEqualTo("BASELINE");
            assertThat(ctx.getBean(MovieRepository.class).count()).isEqualTo(22);
        }
    }

    @Test
    void refusesToStartWhenTheSchemaDoesNotMatchTheEntities() throws Exception {
        try (ConfigurableApplicationContext ctx = start("migrate-drift")) {
            jdbc(ctx).execute("alter table movies drop column tagline");   // someone changed the database by hand
        }
        assertThatThrownBy(() -> start("migrate-drift").close())
                .hasStackTraceContaining("Schema-validation: missing column [tagline]");
    }
}
