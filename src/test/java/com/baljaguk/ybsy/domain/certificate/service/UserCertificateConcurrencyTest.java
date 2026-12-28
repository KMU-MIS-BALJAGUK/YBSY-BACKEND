package com.baljaguk.ybsy.domain.certificate.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.baljaguk.ybsy.domain.certificate.dto.UserCertificateCreateRequest;
import com.baljaguk.ybsy.domain.certificate.dto.CustomCertificateCreateRequest;
import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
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
class UserCertificateConcurrencyTest {
    @Autowired UserCertificateService service;
    @Autowired CustomCertificateService customService;
    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired SemesterService semesters;
    @Autowired SemesterRepository semesterRepository;
    @Autowired CertificateRepository certificates;
    @Autowired EntityManager em;
    @Autowired TransactionTemplate transactions;

    @Test
    @DisplayName("같은 학기에 한 회차를 동시에 선택하면 한 건만 저장된다")
    void duplicateSelection() throws Exception {
        Long[] ids = transactions.execute(status -> {
            User user = users.save(User.ofGoogle("cert-race", "cert-race@example.com"));
            Long semester = semesters.createFirstSemester(user.getId());
            profiles.save(Profile.createFor(user)).changeCurrentSemester(semester);
            LocalDate deadline = LocalDate.of(2099, 1, 10);
            Certificate cert = certificates.saveAndFlush(Certificate.of("동시성 회차", "1회",
                    deadline.minusDays(3), deadline, deadline.plusDays(7), 4, BigDecimal.TEN, null, null));
            em.createNativeQuery("UPDATE certificates SET schedule_status = 'VERIFIED' WHERE id = :id")
                    .setParameter("id", cert.getId()).executeUpdate();
            return new Long[]{user.getId(), cert.getId()};
        });
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> attempt(ids, start));
            var second = pool.submit(() -> attempt(ids, start));
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(service.list(ids[0])).hasSize(1);
        } finally {
            users.deleteById(ids[0]);
            certificates.deleteById(ids[1]);
        }
    }
    @Test
    @DisplayName("학기 전환이 먼저 시작되면 기다리던 회차 선택은 새 학기에 저장된다")
    void selectionAfterSwitch() throws Exception {
        Long[] ids = createSelectionFixture("switch-first");
        try {
            Long next = semesterRepository.save(Semester.empty(ids[0])).getId();
            runOverlapping(() -> semesters.switchSemester(ids[0], next),
                    () -> service.create(ids[0], new UserCertificateCreateRequest(ids[1], null, null)));
            assertThat(semesters.currentForPlans(ids[0]).id()).isEqualTo(next);
            assertThat(service.list(ids[0])).hasSize(1);
        } finally {
            users.deleteById(ids[0]);
            certificates.deleteById(ids[1]);
        }
    }

    @Test
    @DisplayName("회차 선택이 먼저 시작되면 학기 전환 후 이전 학기와 선택이 보존된다")
    void switchAfterSelection() throws Exception {
        Long[] ids = createSelectionFixture("selection-first");
        try {
            Long previous = semesters.currentForPlans(ids[0]).id();
            Long next = semesterRepository.save(Semester.empty(ids[0])).getId();
            runOverlapping(() -> service.create(ids[0], new UserCertificateCreateRequest(ids[1], null, null)),
                    () -> semesters.switchSemester(ids[0], next));
            assertThat(semesterRepository.existsById(previous)).isTrue();
            assertThat(service.list(ids[0])).isEmpty();
            semesters.switchSemester(ids[0], previous);
            assertThat(service.list(ids[0])).hasSize(1);
        } finally {
            users.deleteById(ids[0]);
            certificates.deleteById(ids[1]);
        }
    }

    @Test
    @DisplayName("직접 추가가 동시에 실행돼도 계정당 20개 제한을 넘지 않는다")
    void ownLimitConcurrent() throws Exception {
        Long userId = transactions.execute(status -> {
            User user = users.save(User.ofGoogle("own-limit-race", "own-limit-race@example.com"));
            Long semester = semesters.createFirstSemester(user.getId());
            profiles.save(Profile.createFor(user)).changeCurrentSemester(semester);
            for (int i = 0; i < 19; i++) certificates.save(Certificate.of("동시 제한", "회" + i,
                    LocalDate.of(2099, 1, 1), LocalDate.of(2099, 1, 2), LocalDate.of(2099, 2, 1),
                    4, BigDecimal.TEN, null, user.getId()));
            return user.getId();
        });
        try (var pool = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> attemptCustom(userId, "동시 A", start));
            var second = pool.submit(() -> attemptCustom(userId, "동시 B", start));
            start.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(certificates.countByOwnerId(userId)).isEqualTo(20);
        } finally {
            users.deleteById(userId);
        }
    }

    @Test
    @DisplayName("직접 추가 트랜잭션이 실패하면 회차와 선택을 함께 취소한다")
    void customRollback() {
        Long userId = transactions.execute(status -> {
            User user = users.save(User.ofGoogle("custom-rollback", "custom-rollback@example.com"));
            Long semester = semesters.createFirstSemester(user.getId());
            profiles.save(Profile.createFor(user)).changeCurrentSemester(semester);
            return user.getId();
        });
        try {
            assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(status -> {
                customService.create(userId, customRequest("롤백"));
                throw new IllegalStateException("rollback");
            }));
            assertThat(certificates.countByOwnerId(userId)).isZero();
            assertThat(service.list(userId)).isEmpty();
        } finally {
            users.deleteById(userId);
        }
    }

    private int attemptCustom(Long userId, String name, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            customService.create(userId, customRequest(name));
            return 1;
        } catch (BusinessException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CERTIFICATE_OWN_LIMIT_EXCEEDED);
            return 0;
        }
    }

    private CustomCertificateCreateRequest customRequest(String name) {
        return new CustomCertificateCreateRequest(name, null, null, null,
                LocalDate.of(2099, 2, 1), 4, BigDecimal.TEN, null);
    }

    private Long[] createSelectionFixture(String name) {
        return transactions.execute(status -> {
            User user = users.save(User.ofGoogle(name, name + "@example.com"));
            Long semesterId = semesters.createFirstSemester(user.getId());
            profiles.save(Profile.createFor(user)).changeCurrentSemester(semesterId);
            LocalDate deadline = LocalDate.of(2099, 1, 10);
            Certificate certificate = certificates.saveAndFlush(Certificate.of(name, "1회",
                    deadline.minusDays(3), deadline, deadline.plusDays(7), 4, BigDecimal.TEN, null, null));
            em.createNativeQuery("UPDATE certificates SET schedule_status = 'VERIFIED' WHERE id = :id")
                    .setParameter("id", certificate.getId()).executeUpdate();
            return new Long[]{user.getId(), certificate.getId()};
        });
    }

    private void runOverlapping(Runnable first, Runnable second) throws Exception {
        try (var pool = Executors.newSingleThreadExecutor()) {
            var started = new CountDownLatch(1);
            var pending = transactions.execute(status -> {
                first.run();
                var future = pool.submit(() -> { started.countDown(); second.run(); });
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

    private int attempt(Long[] ids, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            service.create(ids[0], new UserCertificateCreateRequest(ids[1], null, null));
            return 1;
        } catch (BusinessException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CERTIFICATE_ALREADY_SELECTED);
            return 0;
        }
    }
}
