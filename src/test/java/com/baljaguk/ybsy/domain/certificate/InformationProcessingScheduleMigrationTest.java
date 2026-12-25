package com.baljaguk.ybsy.domain.certificate;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Date;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

class InformationProcessingScheduleMigrationTest {
    private static final String ROOT = "db/migration/";
    private static final String MIGRATION = ROOT + "V202612251939__add_2027_information_processing_schedules.sql";
    private DataSource dataSource;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        var ds = new SingleConnectionDataSource();
        ds.setSuppressClose(true);
        ds.setDriverClassName("org.h2.Driver");
        ds.setUrl("jdbc:h2:mem:cert_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        dataSource = ds;
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE users (id BIGINT PRIMARY KEY)");
        jdbc.execute("INSERT INTO users (id) VALUES (1)");
        execute(ROOT + "V202612232116__create_certificates.sql");
        execute(ROOT + "V202612232117__seed_certificate_rounds.sql");
    }

    @AfterEach
    void tearDown() {
        ((SingleConnectionDataSource) dataSource).destroy();
    }

    private void execute(String path) {
        new ResourceDatabasePopulator(new ClassPathResource(path)).execute(dataSource);
    }

    @Test
    @DisplayName("기존 예상 회차의 ID를 유지하고 공식 3회 실기 날짜를 등록한다")
    void officialSchedules() {
        Long originalId = jdbc.queryForObject("SELECT id FROM certificates WHERE name=? AND round=? AND owner_id IS NULL", Long.class,
                "정보처리기사", "2027년 정기 1회 필기 (예정)");
        execute(MIGRATION);
        assertThat(jdbc.queryForObject("SELECT id FROM certificates WHERE name=? AND round=? AND owner_id IS NULL", Long.class,
                "정보처리기사", "2027년 정기 1회 필기 (예정)")).isEqualTo(originalId);
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, originalId).toLocalDate())
                .hasToString("2027-02-12");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates WHERE owner_id IS NULL AND name IN ('정보처리기사','정보처리산업기사') AND round LIKE '2027년 정기%'", Integer.class)).isEqualTo(12);
        for (String name : new String[]{"정보처리기사", "정보처리산업기사"}) {
            var rows = jdbc.queryForList("SELECT exam_date, exam_end_date, schedule_status FROM certificates WHERE owner_id IS NULL AND name=? AND round=?", name, "2027년 정기 3회 실기");
            assertThat(rows).hasSize(1);
            assertThat(rows.get(0).get("exam_date").toString()).isEqualTo("2027-11-06");
            assertThat(rows.get(0).get("exam_end_date")).isNull();
            assertThat(rows.get(0).get("schedule_status")).isEqualTo("VERIFIED");
        }
    }

    @Test
    @DisplayName("사전에 다른 공용 일정과 두 이름이 있어도 ID와 개인 회차를 보존하며 공용 날짜를 갱신한다")
    void preexistingRows() {
        insert("2027년 정기 1회 필기", null);
        insert("2027년 정기 2회 필기", null);
        insert("2027년 정기 2회 필기", 1L);
        Long publicId = id("2027년 정기 2회 필기", null);
        Long privateId = id("2027년 정기 2회 필기", 1L);
        Long oldId = id("2027년 정기 1회 필기 (예정)", null);
        Long canonicalId = id("2027년 정기 1회 필기", null);
        execute(MIGRATION);
        assertThat(id("2027년 정기 2회 필기", null)).isEqualTo(publicId);
        assertThat(id("2027년 정기 1회 필기 (예정)", null)).isEqualTo(oldId);
        assertThat(id("2027년 정기 1회 필기", null)).isEqualTo(canonicalId);
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, publicId).toLocalDate()).hasToString("2027-02-01");
        assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE id=?", String.class, publicId)).isEqualTo("UNVERIFIED");
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, privateId).toLocalDate()).hasToString("2027-02-01");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM certificates WHERE owner_id IS NULL AND name=? AND round=?", Integer.class,
                "정보처리기사", "2027년 정기 2회 필기")).isEqualTo(1);
    }

    @Test
    @DisplayName("더 구체적인 확정 시험일과 출처 및 기존 미확인 일정을 보존한다")
    void preserveVerifiedAndUnverified() {
        insert("2027년 정기 1회 실기", null);
        Long verifiedId = id("2027년 정기 1회 실기", null);
        jdbc.update("UPDATE certificates SET apply_start='2027-03-22', apply_end='2027-03-25', exam_date='2027-04-25', source_url='https://example.org/newer' WHERE id=?", verifiedId);
        insert("2027년 정기 2회 필기", null);
        Long unverifiedId = id("2027년 정기 2회 필기", null);
        jdbc.update("UPDATE certificates SET schedule_status='UNVERIFIED' WHERE id=?", unverifiedId);
        execute(MIGRATION);
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, verifiedId).toLocalDate()).hasToString("2027-04-25");
        assertThat(jdbc.queryForObject("SELECT source_url FROM certificates WHERE id=?", String.class, verifiedId)).isEqualTo("https://example.org/newer");
        assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE id=?", String.class, verifiedId)).isEqualTo("VERIFIED");
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, unverifiedId).toLocalDate()).hasToString("2027-02-01");
    }

    @Test
    @DisplayName("시험일이 달라도 공식 접수 기간이 일치하면 접수 확인 상태를 보존한다")
    void registrationVerificationDoesNotDependOnExamDate() {
        insert("2027년 정기 1회 실기", null);
        Long publicId = id("2027년 정기 1회 실기", null);
        jdbc.update("UPDATE certificates SET apply_start='2027-03-22', apply_end='2027-03-25', exam_date='2027-06-01', source_url='https://example.org/newer' WHERE id=?", publicId);
        insert("2027년 정기 1회 실기", 1L);
        Long privateId = id("2027년 정기 1회 실기", 1L);
        jdbc.update("UPDATE certificates SET apply_start='2027-03-22', apply_end='2027-03-25', exam_date='2027-06-01' WHERE id=?", privateId);
        execute(MIGRATION);
        execute(ROOT + "V202612252352__add_certificate_registration_verified.sql");
        assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE id=?", String.class, publicId)).isEqualTo("UNVERIFIED");
        assertThat(jdbc.queryForObject("SELECT registration_verified FROM certificates WHERE id=?", Boolean.class, publicId)).isTrue();
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, publicId).toLocalDate()).hasToString("2027-06-01");
        assertThat(jdbc.queryForObject("SELECT registration_verified FROM certificates WHERE id=?", Boolean.class, privateId)).isFalse();
    }

    @Test
    @DisplayName("3회 실기 공용 회차는 시험일이 달라도 두 종목의 공식 접수 기간을 확인한다")
    void thirdPracticalRegistrationIndependentOfExamDate() {
        for (String name : new String[]{"정보처리기사", "정보처리산업기사"}) {
            jdbc.update("INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, schedule_status, prep_weeks, default_study_hours, owner_id, source_url, created_at, updated_at) VALUES (?, '2027년 정기 3회 실기', '2027-09-21', '2027-09-24', '2027-11-07', 'VERIFIED', 6, 8, NULL, 'https://example.org/newer', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", name);
            jdbc.update("INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, schedule_status, prep_weeks, default_study_hours, owner_id, created_at, updated_at) VALUES (?, '2027년 정기 3회 실기', '2027-09-21', '2027-09-24', '2027-11-07', 'UNVERIFIED', 6, 8, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", name);
        }
        execute(MIGRATION);
        execute(ROOT + "V202612252352__add_certificate_registration_verified.sql");
        for (String name : new String[]{"정보처리기사", "정보처리산업기사"}) {
            var shared = jdbc.queryForMap("SELECT exam_date, schedule_status, registration_verified, source_url FROM certificates WHERE owner_id IS NULL AND name=? AND round='2027년 정기 3회 실기'", name);
            assertThat(shared.get("exam_date").toString()).isEqualTo("2027-11-07");
            assertThat(shared.get("schedule_status")).isEqualTo("UNVERIFIED");
            assertThat(shared.get("registration_verified")).isEqualTo(true);
            assertThat(shared.get("source_url")).isEqualTo("https://example.org/newer");
            assertThat(jdbc.queryForObject("SELECT registration_verified FROM certificates WHERE owner_id=1 AND name=? AND round='2027년 정기 3회 실기'", Boolean.class, name)).isFalse();
        }
    }

    @Test
    @DisplayName("3회 실기 접수 기간이 공고와 다르면 확인된 마감으로 표시하지 않는다")
    void thirdPracticalRegistrationMismatch() {
        for (String name : new String[]{"정보처리기사", "정보처리산업기사"}) {
            jdbc.update("INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, schedule_status, prep_weeks, default_study_hours, owner_id, created_at, updated_at) VALUES (?, '2027년 정기 3회 실기', '2027-09-20', '2027-09-23', '2027-11-07', 'VERIFIED', 6, 8, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", name);
        }
        execute(MIGRATION);
        execute(ROOT + "V202612252352__add_certificate_registration_verified.sql");
        for (String name : new String[]{"정보처리기사", "정보처리산업기사"}) {
            assertThat(jdbc.queryForObject("SELECT registration_verified FROM certificates WHERE owner_id IS NULL AND name=? AND round='2027년 정기 3회 실기'", Boolean.class, name)).isFalse();
        }
    }

    @Test
    @DisplayName("공고와 일치하지 않는 접수 기간은 확인된 마감으로 표시하지 않는다")
    void unverifiedRegistrationWhenDatesDiffer() {
        insert("2027년 정기 2회 필기", null);
        Long publicId = id("2027년 정기 2회 필기", null);
        execute(MIGRATION);
        execute(ROOT + "V202612252352__add_certificate_registration_verified.sql");
        assertThat(jdbc.queryForObject("SELECT registration_verified FROM certificates WHERE id=?", Boolean.class, publicId)).isFalse();
    }

    @Test
    @DisplayName("충돌한 확정 일정을 미확인으로 바꾼 뒤 다시 실행해도 원래 날짜와 출처를 보존한다")
    void repeatKeepsConflictingVerifiedData() {
        insert("2027년 정기 2회 필기", null);
        Long publicId = id("2027년 정기 2회 필기", null);
        jdbc.update("UPDATE certificates SET source_url='https://example.org/newer' WHERE id=?", publicId);
        execute(MIGRATION);
        execute(MIGRATION);
        assertThat(jdbc.queryForObject("SELECT exam_date FROM certificates WHERE id=?", Date.class, publicId).toLocalDate()).hasToString("2027-02-01");
        assertThat(jdbc.queryForObject("SELECT source_url FROM certificates WHERE id=?", String.class, publicId)).isEqualTo("https://example.org/newer");
        assertThat(jdbc.queryForObject("SELECT schedule_status FROM certificates WHERE id=?", String.class, publicId)).isEqualTo("UNVERIFIED");
    }

    private Long id(String round, Long owner) {
        return owner == null
                ? jdbc.queryForObject("SELECT id FROM certificates WHERE name=? AND round=? AND owner_id IS NULL", Long.class, "정보처리기사", round)
                : jdbc.queryForObject("SELECT id FROM certificates WHERE name=? AND round=? AND owner_id=?", Long.class, "정보처리기사", round, owner);
    }

    private void insert(String round, Long owner) {
        jdbc.update("INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, schedule_status, prep_weeks, default_study_hours, owner_id, created_at, updated_at) VALUES (?, ?, '2027-01-01', '2027-01-02', '2027-02-01', 'VERIFIED', 6, 8, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", "정보처리기사", round, owner);
    }
}
