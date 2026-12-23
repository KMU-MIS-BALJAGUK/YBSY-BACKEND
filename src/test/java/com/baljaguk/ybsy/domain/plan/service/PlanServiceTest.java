package com.baljaguk.ybsy.domain.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class PlanServiceTest {
    @Autowired private PlanService plans;
    @Autowired private SemesterService semesters;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private UserRepository users;
    @Autowired private ProfileRepository profiles;
    @Autowired private TransactionTemplate transactions;

    @Test
    @DisplayName("29개인 학기에 동시에 두 건을 등록하면 한 건만 성공한다")
    void concurrentLimit() throws Exception {
        // 각 작업이 별도 트랜잭션에서 커밋된 데이터를 봐야 하므로 테스트 종료 시 직접 정리한다.
        Long id = createUser();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 29; i++) plans.create(id, request("계획" + i));
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> register(id, "가", start));
            var second = pool.submit(() -> register(id, "나", start));
            start.countDown();

            assertThat(first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS)).isOne();
            assertThat(plans.list(id)).hasSize(30);
        } finally {
            users.deleteById(id);
        }
    }

    private Long createUser() {
        return transactions.execute(status -> {
            User user = users.save(User.ofGoogle("plan-race", "race@example.com"));
            profiles.save(Profile.createFor(user)).changeCurrentSemester(semesters.createFirstSemester(user.getId()));
            return user.getId();
        });
    }

    @Test
    @DisplayName("학기 전환이 커밋되기를 기다린 계획은 새 학기에 등록된다")
    void registerDuringSwitch() throws Exception {
        Long id = createUser();
        try {
            Long next = semesterRepository.save(Semester.empty(id)).getId();
            runOverlapping(() -> semesters.switchSemester(id, next),
                    () -> plans.create(id, request("전환 중 등록")));

            assertThat(semesters.currentForPlans(id).id()).isEqualTo(next);
            assertThat(plans.list(id)).singleElement().satisfies(plan ->
                    assertThat(plan.title()).isEqualTo("전환 중 등록"));
        } finally {
            users.deleteById(id);
        }
    }

    @Test
    @DisplayName("등록이 먼저 시작되면 학기 전환 후에도 이전 학기와 계획이 보존된다")
    void switchDuringRegistration() throws Exception {
        Long id = createUser();
        try {
            Long previous = semesters.currentForPlans(id).id();
            Long next = semesterRepository.save(Semester.empty(id)).getId();
            runOverlapping(() -> plans.create(id, request("등록 중 전환")),
                    () -> semesters.switchSemester(id, next));

            assertThat(semesters.currentForPlans(id).id()).isEqualTo(next);
            assertThat(plans.list(id)).isEmpty();
            semesters.switchSemester(id, previous);
            assertThat(plans.list(id)).singleElement().satisfies(plan ->
                    assertThat(plan.title()).isEqualTo("등록 중 전환"));
        } finally {
            users.deleteById(id);
        }
    }

    // 첫 작업이 커밋되기 전에 두 번째 연결에서 요청을 시작하고, 커밋 이후 완료되는지 확인한다.
    private void runOverlapping(Runnable first, Runnable second) throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            var started = new CountDownLatch(1);
            var pending = transactions.execute(status -> {
                first.run();
                var future = pool.submit(() -> {
                    started.countDown();
                    second.run();
                });
                try {
                    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThrows(TimeoutException.class, () -> future.get(200, TimeUnit.MILLISECONDS));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(e);
                }
                return future;
            });
            pending.get(10, TimeUnit.SECONDS);
        }
    }

    private int register(Long id, String title, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            plans.create(id, request(title));
            return 1;
        } catch (BusinessException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLAN_LIMIT_EXCEEDED);
            return 0;
        }
    }

    private PlanCreateRequest request(String title) {
        return new PlanCreateRequest(title, PlanType.ACTIVITY, null, null, 1, 16, null, null,
                BigDecimal.ONE, PlanPriority.NORMAL, null, false, null, null);
    }
}
