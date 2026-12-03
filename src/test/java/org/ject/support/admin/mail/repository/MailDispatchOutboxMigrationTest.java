package org.ject.support.admin.mail.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.ject.support.base.TestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class MailDispatchOutboxMigrationTest extends TestSupport {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.2");

    @Test
    @DisplayName("실제 V1부터 V44까지 적용한 DB에서 후속 메일 migration과 기존 작업을 검증한다")
    void 실제_V44_DB에서_후속_메일_migration과_기존_작업을_검증한다() throws SQLException {
        // given
        String body = "a".repeat(65_536);
        // 실제 V1~V44 migration을 적용해 운영 테이블 제약을 함께 검증
        Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .target("44")
                .load().migrate();

        try (Connection connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        INSERT INTO mail_dispatch_job
                            (id, scenario_id, recruit_id, requested_by_admin_id, idempotency_key,
                             status, target_count, requested_at, subject_template, body_template)
                        VALUES (1, 1, 2, 3, 'legacy-request', 'REQUESTED', 1,
                                '2026-10-04 12:00:00', '기존 제목', '기존 본문')
                        """);
                statement.execute("""
                        INSERT INTO mail_dispatch_target (dispatch_job_id, apply_id, email, status)
                        VALUES (1, 90, 'legacy@ject.kr', 'PENDING')
                        """);
            }

            Flyway flyway = Flyway.configure()
                    .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                    .target("48")
                    .load();
            flyway.migrate();

            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                        INSERT INTO mail_dispatch_outbox
                            (dispatch_job_id, apply_id, email, subject, body, status, claim_token)
                        VALUES (1, 90, 'pending@ject.kr', '제목', '본문', 'PENDING', NULL),
                               (1, 91, 'processing@ject.kr', '제목', '본문', 'PROCESSING', 'old-claim'),
                               (1, 92, 'unknown@ject.kr', '제목', '본문', 'UNKNOWN', 'unknown-claim')
                        """);
            }
            Flyway.configure()
                    .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                    .load().migrate();

            // 사용자 변수 정의와 발송 입력값 저장 구조 제거 확인
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("""
                         SELECT
                             (SELECT COUNT(*) FROM information_schema.tables
                              WHERE table_schema = DATABASE() AND table_name = 'mail_scenario_variables') AS variable_tables,
                             (SELECT COUNT(*) FROM information_schema.columns
                              WHERE table_schema = DATABASE() AND table_name = 'mail_dispatch_job'
                                AND column_name = 'input_variables_json') AS variable_columns
                         """)) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getInt("variable_tables")).isZero();
                assertThat(resultSet.getInt("variable_columns")).isZero();
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("""
                         SELECT status, attempt_count, next_attempt_at
                         FROM mail_dispatch_outbox WHERE apply_id IN (90, 91, 92) ORDER BY apply_id
                         """)) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("status")).isEqualTo("PENDING");
                assertThat(resultSet.getInt("attempt_count")).isZero();
                assertThat(resultSet.getTimestamp("next_attempt_at")).isNull();
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("status")).isEqualTo("PROCESSING");
                assertThat(resultSet.getInt("attempt_count")).isEqualTo(1);
                assertThat(resultSet.getTimestamp("next_attempt_at")).isNull();
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("status")).isEqualTo("UNKNOWN");
                assertThat(resultSet.getInt("attempt_count")).isEqualTo(1);
                assertThat(resultSet.getTimestamp("next_attempt_at")).isNull();
                assertThat(resultSet.next()).isFalse();
            }

            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT COLUMN_NAME
                    FROM INFORMATION_SCHEMA.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME = 'mail_dispatch_outbox'
                      AND INDEX_NAME = 'idx_mail_dispatch_outbox_status_id'
                    ORDER BY SEQ_IN_INDEX
                    """)) {
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertThat(resultSet.next()).isTrue();
                    assertThat(resultSet.getString("COLUMN_NAME")).isEqualTo("status");
                    assertThat(resultSet.next()).isTrue();
                    assertThat(resultSet.getString("COLUMN_NAME")).isEqualTo("id");
                    assertThat(resultSet.next()).isFalse();
                }
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("""
                         SELECT request_fingerprint, unknown_count, excluded_count, claim_started_at, scheduled_at,
                                scenario_type_snapshot,
                                idempotency_key, status, target_count, subject_template, body_template
                         FROM mail_dispatch_job WHERE id = 1
                         """)) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("request_fingerprint")).isNull();
                assertThat(resultSet.getInt("unknown_count")).isZero();
                assertThat(resultSet.getInt("excluded_count")).isZero();
                assertThat(resultSet.getTimestamp("claim_started_at")).isNull();
                assertThat(resultSet.getTimestamp("scheduled_at")).isNull();
                assertThat(resultSet.getString("scenario_type_snapshot")).isNull();
                assertThat(resultSet.getString("idempotency_key")).isEqualTo("legacy-request");
                assertThat(resultSet.getString("status")).isEqualTo("REQUESTED");
                assertThat(resultSet.getInt("target_count")).isEqualTo(1);
                assertThat(resultSet.getString("subject_template")).isEqualTo("기존 제목");
                assertThat(resultSet.getString("body_template")).isEqualTo("기존 본문");
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("""
                         SELECT selection_result_snapshot FROM mail_dispatch_target
                         WHERE dispatch_job_id = 1 AND apply_id = 90
                         """)) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("selection_result_snapshot")).isNull();
            }

            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("""
                         SELECT exclusion_reason FROM mail_dispatch_target
                         WHERE dispatch_job_id = 1 AND apply_id = 90
                         """)) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("exclusion_reason")).isNull();
            }

            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT COLUMN_NAME
                    FROM INFORMATION_SCHEMA.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME = 'mail_dispatch_job'
                      AND INDEX_NAME = 'idx_mail_dispatch_job_due'
                    ORDER BY SEQ_IN_INDEX
                    """)) {
                try (ResultSet resultSet = statement.executeQuery()) {
                    assertThat(resultSet.next()).isTrue();
                    assertThat(resultSet.getString("COLUMN_NAME")).isEqualTo("status");
                    assertThat(resultSet.next()).isTrue();
                    assertThat(resultSet.getString("COLUMN_NAME")).isEqualTo("scheduled_at");
                    assertThat(resultSet.next()).isTrue();
                    assertThat(resultSet.getString("COLUMN_NAME")).isEqualTo("id");
                    assertThat(resultSet.next()).isFalse();
                }
            }

            // when
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO mail_dispatch_outbox (dispatch_job_id, apply_id, email, subject, body, status)
                    VALUES (1, 2, ?, ?, ?, 'PENDING')
                    """)) {
                statement.setString(1, "applicant@ject.kr");
                statement.setString(2, "안내");
                statement.setString(3, body);
                assertThat(statement.executeUpdate()).isOne();
            }

            // then
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT body FROM mail_dispatch_outbox WHERE dispatch_job_id = 1 AND apply_id = 2");
                 ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                assertThat(resultSet.getString("body")).isEqualTo(body);
            }

            assertThatThrownBy(() -> {
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO mail_dispatch_outbox (dispatch_job_id, apply_id, email, subject, body, status)
                        VALUES (1, 2, 'applicant@ject.kr', '안내', '중복 대상', 'PENDING')
                        """)) {
                    statement.executeUpdate();
                }
            }).isInstanceOf(SQLException.class)
                    .satisfies(exception -> assertThat(((SQLException) exception).getSQLState())
                            .startsWith("23"));
        }
    }
}
