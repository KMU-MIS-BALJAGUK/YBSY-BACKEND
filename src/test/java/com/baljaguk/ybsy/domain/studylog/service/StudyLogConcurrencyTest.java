package com.baljaguk.ybsy.domain.studylog.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.baljaguk.ybsy.domain.certificate.CertificateFixture;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.studylog.dto.StudyLogSaveRequest;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** 여러 스레드가 각자 커밋해야 해서 @Transactional 을 붙이지 않고, 만든 데이터는 직접 지운다. */
@SpringBootTest
@ActiveProfiles("test")
class StudyLogConcurrencyTest {

    @Autowired private StudyLogService studyLogService;
    @Autowired private SemesterService semesterService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private CertificateRepository certificateRepository;
    @Autowired private JdbcTemplate jdbc;

    private Long userId;
    private Long certificateId;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(User.ofGoogle("log-concurrent", "log-concurrent@example.com"));
        userId = user.getId();
        Profile profile = Profile.createFor(user);
        profile.changeCurrentSemester(semesterService.createFirstSemester(userId));
        profileRepository.saveAndFlush(profile);
        certificateId = certificateRepository.save(
                CertificateFixture.round("동시 기록 시험", "1회", LocalDate.of(2027, 3, 1), userId)).getId();
    }

    @AfterEach
    void cleanUp() {
        for (String table : List.of("study_logs", "profiles", "semesters")) {
            jdbc.update("DELETE FROM " + table + " WHERE user_id = ?", userId);
        }
        jdbc.update("DELETE FROM certificates WHERE owner_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    @DisplayName("같은 날 같은 일을 동시에 저장해도 모두 성공하고 기록은 한 줄이다")
    void concurrentSavesKeepOneRow() throws Exception {
        int count = 4;
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 1; i <= count; i++) {
                var request = new StudyLogSaveRequest(
                        LocalDate.of(2026, 9, 1), null, certificateId, BigDecimal.valueOf(i));
                results.add(executor.submit(() -> {
                    start.await();
                    return studyLogService.save(userId, request);
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get(20, TimeUnit.SECONDS); // 실패한 저장이 있으면 여기서 예외가 난다
            }
        }

        assertThat(studyLogService.list(userId, null, null)).hasSize(1);
    }
}
