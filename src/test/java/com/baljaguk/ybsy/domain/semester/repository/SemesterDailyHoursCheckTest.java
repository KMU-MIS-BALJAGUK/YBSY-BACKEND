package com.baljaguk.ybsy.domain.semester.repository;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * DB CHECK chk_semesters_daily_hours_total (V202612021912). 서비스·엔티티를 거치지 않고 SQL 로 직접 넣어
 * "마지막 방어선"인 DB 제약이 실제로 걸려 있는지 확인한다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class SemesterDailyHoursCheckTest {

    @Autowired private UserRepository userRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @DisplayName("요일별 시간이 모두 비었거나, 모두 있고 합계가 1 이상이면 저장된다")
    void acceptAllNullOrAllFilled() {
        Long userId = newUserId();

        assertThatCode(() -> insert(userId, "NULL, NULL, NULL, NULL, NULL, NULL, NULL")).doesNotThrowAnyException();
        assertThatCode(() -> insert(userId, "0, 0, 0, 0, 0, 0, 1")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("요일별 시간이 일부만 비어 있으면 DB 가 거부한다")
    void rejectPartiallyNull() {
        Long userId = newUserId();

        assertThatThrownBy(() -> insert(userId, "6, NULL, NULL, NULL, NULL, NULL, NULL"))
                .isInstanceOf(PersistenceException.class);
    }

    @Test
    @DisplayName("요일별 시간 합계가 0 이면 DB 가 거부한다")
    void rejectZeroTotal() {
        Long userId = newUserId();

        assertThatThrownBy(() -> insert(userId, "0, 0, 0, 0, 0, 0, 0"))
                .isInstanceOf(PersistenceException.class);
    }

    private Long newUserId() {
        return userRepository.saveAndFlush(User.ofGoogle("sub-1", "a@example.com")).getId();
    }

    private void insert(Long userId, String hours) {
        entityManager.createNativeQuery("""
                        INSERT INTO semesters (user_id, mon_hours, tue_hours, wed_hours, thu_hours, fri_hours, sat_hours, sun_hours,
                                               created_at, updated_at)
                        VALUES (:userId, %s, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)""".formatted(hours))
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
