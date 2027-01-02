package com.baljaguk.ybsy.domain.studylog.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.certificate.CertificateFixture;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** 서비스 검증을 거치지 않고 SQL 로 직접 넣어 DB 제약을 확인한다. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class StudyLogConstraintTest {

    @Autowired private UserRepository userRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private CertificateRepository certificateRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbc;

    private Long userId;
    private Long semesterId;
    private Long certificateId;

    @BeforeEach
    void setUp() {
        userId = userRepository.save(User.ofGoogle("log-db", "log-db@example.com")).getId();
        semesterId = semesterRepository.save(Semester.empty(userId)).getId();
        certificateId = certificateRepository.save(
                CertificateFixture.round("제약 시험", "1회", LocalDate.of(2027, 3, 1), userId)).getId();
        entityManager.flush();
    }

    @Test
    @DisplayName("같은 학기·같은 자격증·같은 날의 기록은 두 줄이 될 수 없다")
    void uniquePerDay() {
        insert(certificateId, "1");

        assertThatThrownBy(() -> insert(certificateId, "2")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("계획도 자격증도 없는 기록은 넣을 수 없다")
    void targetRequired() {
        assertThatThrownBy(() -> insert(null, "1")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("24시간을 넘는 기록은 넣을 수 없다")
    void hoursRange() {
        assertThatThrownBy(() -> insert(certificateId, "24.01")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("사용자를 지우면 기록도 지워진다")
    void cascadeOnUserDelete() {
        insert(certificateId, "1");

        jdbc.update("DELETE FROM users WHERE id = ?", userId);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM study_logs WHERE user_id = ?", Long.class, userId)).isZero();
    }

    private void insert(Long certificate, String hours) {
        jdbc.update("""
                INSERT INTO study_logs (user_id, semester_id, certificate_id, study_date, hours, created_at, updated_at)
                VALUES (?, ?, ?, DATE '2026-09-01', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, userId, semesterId, certificate, new java.math.BigDecimal(hours));
    }
}
