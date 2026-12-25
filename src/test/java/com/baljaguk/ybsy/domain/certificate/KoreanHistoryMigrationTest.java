package com.baljaguk.ybsy.domain.certificate;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** 운영·공유 데이터에 의존하지 않는 독립 DB에서 실제 마이그레이션 SQL을 검증한다. */
class KoreanHistoryMigrationTest {
    private static final String NAME = "한국사능력검정시험 심화";
    private static final String SOURCE = "https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163";
    private static final String SCRIPT = "db/migration/V202612241610__add_2027_korean_history_rounds.sql";
    private static final String[][] OFFICIAL = {
            {"제82회", "2027-01-12", "2027-01-19", "2027-02-13"},
            {"제83회", "2027-04-20", "2027-04-27", "2027-05-23"},
            {"제84회", "2027-07-06", "2027-07-13", "2027-08-07"},
            {"제85회", "2027-09-06", "2027-09-13", "2027-10-16"},
            {"제86회", "2027-11-02", "2027-11-09", "2027-11-27"}
    };

    private SingleConnectionDataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void createDatabase() {
        dataSource = new SingleConnectionDataSource("jdbc:h2:mem:history_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE", "sa", "", true);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE users (id BIGINT NOT NULL PRIMARY KEY)");
        jdbc.update("INSERT INTO users (id) VALUES (1)");
        run("db/migration/V202612232116__create_certificates.sql");
    }

    @AfterEach
    void closeDatabase() {
        if (dataSource != null) dataSource.destroy();
    }

    private void run(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    private void existing(String round, String start, String end, String exam, String examEnd,
                          Long owner, String status) {
        jdbc.update("""
                INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date,
                    prep_weeks, default_study_hours, source_url, owner_id, schedule_status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, 4, 5, 'https://example.org/existing', ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, NAME, round, LocalDate.parse(start), LocalDate.parse(end), LocalDate.parse(exam),
                examEnd == null ? null : LocalDate.parse(examEnd), owner, status);
    }

    @Test
    @DisplayName("빈 DB에서 한국사 공식 회차 다섯 건의 날짜와 출처를 등록한다")
    void insertsOfficialRoundsIntoEmptyDatabase() {
        run(SCRIPT);
        for (String[] row : OFFICIAL) {
            var actual = jdbc.queryForMap("SELECT apply_start, apply_end, exam_date, schedule_status, source_url FROM certificates WHERE owner_id IS NULL AND name = ? AND round = ?", NAME, row[0]);
            assertThat(actual.get("apply_start").toString()).isEqualTo(row[1]);
            assertThat(actual.get("apply_end").toString()).isEqualTo(row[2]);
            assertThat(actual.get("exam_date").toString()).isEqualTo(row[3]);
            assertThat(actual.get("schedule_status")).isEqualTo("VERIFIED");
            assertThat(actual.get("source_url")).isEqualTo(SOURCE);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates WHERE owner_id IS NULL AND name = ?", Integer.class, NAME)).isEqualTo(5);
    }

    @Test
    @DisplayName("기존 공용 일정이 다르면 미확인 처리하고 개인 회차는 보존한다")
    void preservesExistingRowsAndSkipsDuplicates() {
        existing("제82회", "2027-01-12", "2027-01-19", "2027-02-14", null, null, "VERIFIED");
        existing("제83회", "2027-04-20", "2027-04-27", "2027-05-24", null, 1L, "VERIFIED");
        existing("제84회", "2027-07-05", "2027-07-13", "2027-08-07", null, null, "VERIFIED");
        existing("제85회", "2027-09-06", "2027-09-13", "2027-10-16", "2027-10-17", null, "VERIFIED");
        existing("제86회", "2027-11-02", "2027-11-09", "2027-11-27", null, null, "VERIFIED");

        run(SCRIPT);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates WHERE owner_id IS NULL AND name = ?", Integer.class, NAME)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE owner_id IS NULL AND name = ? AND round = '제82회'", LocalDate.class, NAME)).isEqualTo(LocalDate.of(2027, 2, 14));
        for (String round : new String[]{"제82회", "제84회", "제85회"}) {
            assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE owner_id IS NULL AND name = ? AND round = ?", String.class, NAME, round)).isEqualTo("UNVERIFIED");
        }
        assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE owner_id IS NULL AND name = ? AND round = '제86회'", String.class, NAME)).isEqualTo("VERIFIED");
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE owner_id IS NULL AND name = ? AND round = '제83회'", LocalDate.class, NAME)).isEqualTo(LocalDate.of(2027, 5, 23));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates WHERE owner_id = 1 AND name = ? AND round = '제83회' AND schedule_status = 'VERIFIED'", Integer.class, NAME)).isEqualTo(1);
    }
}
