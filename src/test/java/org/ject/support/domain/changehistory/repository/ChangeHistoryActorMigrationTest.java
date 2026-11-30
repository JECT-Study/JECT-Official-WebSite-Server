package org.ject.support.domain.changehistory.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.ject.support.base.TestSupport;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ChangeHistoryActorMigrationTest extends TestSupport {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.2");

    @Test
    void 기존_변경이력은_USER로_보존하고_작업자_유형별_식별자_제약을_적용한다() throws SQLException {
        Flyway.configure()
            .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
            .target("59")
            .load()
            .migrate();

        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             Statement statement = connection.createStatement()) {
            statement.execute("""
                INSERT INTO change_history (domain, action_type, target_id, actor_id)
                VALUES ('MEMBER', 'UPDATE', '7', 42)
                """);

            Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .load()
                .migrate();

            try (var rows = statement.executeQuery(
                    "SELECT actor_type, actor_id, actor_key FROM change_history WHERE target_id = '7'")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString("actor_type")).isEqualTo("USER");
                assertThat(rows.getLong("actor_id")).isEqualTo(42L);
                assertThat(rows.getString("actor_key")).isNull();
                assertThat(rows.next()).isFalse();
            }

            statement.execute("""
                INSERT INTO change_history (domain, action_type, target_id, actor_type, actor_id, actor_key)
                VALUES ('MEMBER', 'UPDATE', 'system', 'SYSTEM', NULL, 'RECRUIT_SCHEDULER')
                """);

            assertThatThrownBy(() -> statement.execute("""
                INSERT INTO change_history (domain, action_type, target_id, actor_type, actor_id, actor_key)
                VALUES ('MEMBER', 'UPDATE', 'invalid', 'USER', NULL, NULL)
                """))
                .isInstanceOf(SQLException.class)
                .satisfies(exception -> assertThat(((SQLException) exception).getMessage())
                    .contains("chk_change_history_actor_identity"));
        }
    }
}
