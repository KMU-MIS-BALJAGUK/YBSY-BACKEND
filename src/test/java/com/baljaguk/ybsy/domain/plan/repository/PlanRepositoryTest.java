package com.baljaguk.ybsy.domain.plan.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class PlanRepositoryTest {
    @Autowired private UserRepository users;
    @Autowired private SemesterRepository semesters;
    @Autowired private PlanRepository plans;
    @Autowired private EntityManager em;

    @Test
    @DisplayName("내 학기 계획만 유형과 시작 주차 순으로 정렬하고 타인 조건으로는 조회되지 않는다")
    void listOwned() {
        Long me = users.save(User.ofGoogle("owner", "owner@example.com")).getId();
        Long other = users.save(User.ofGoogle("peer", "peer@example.com")).getId();
        Long current = semesters.save(Semester.empty(me)).getId();
        Long past = semesters.save(Semester.empty(me)).getId();
        save(me, current, "발표", PlanType.PROJECT, 1);
        save(me, current, "봉사", PlanType.ACTIVITY, 5);
        save(me, current, "운동", PlanType.ACTIVITY, 2);
        save(me, past, "과거", PlanType.ACTIVITY, 1);

        var result = plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(me, current);
        assertThat(result).extracting(Plan::getTitle).containsExactly("운동", "봉사", "발표");
        assertThat(plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(other, current)).isEmpty();
    }

    @Test
    @DisplayName("API를 거치지 않고 0.5시간 단위를 어겨도 DB가 거절한다")
    void databaseHoursConstraint() {
        Long user = users.save(User.ofGoogle("db-plan", "db-plan@example.com")).getId();
        Long semester = semesters.save(Semester.empty(user)).getId();
        save(user, semester, "동아리", PlanType.ACTIVITY, 1);
        em.flush();

        assertThatThrownBy(() -> em.createNativeQuery("""
                UPDATE plans SET hours_per_week = 1.2 WHERE user_id = :user AND semester_id = :semester
                """).setParameter("user", user).setParameter("semester", semester).executeUpdate())
                .isInstanceOf(PersistenceException.class);
    }

    private void save(Long user, Long semester, String title, PlanType type, int week) {
        plans.save(Plan.create(user, semester, title, type, null, null, new PlanPeriod(week, 16, null, null),
                BigDecimal.ONE, PlanPriority.NORMAL, false, null, List.of()));
    }
}
