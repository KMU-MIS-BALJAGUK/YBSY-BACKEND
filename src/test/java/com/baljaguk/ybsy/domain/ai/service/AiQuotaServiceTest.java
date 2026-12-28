package com.baljaguk.ybsy.domain.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.baljaguk.ybsy.domain.ai.entity.AiUsage;
import com.baljaguk.ybsy.domain.ai.repository.AiUsageRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 하루 20회 제한 (원본 consume_ai_quota). 롤백·동시 요청을 봐야 해서 테스트에 @Transactional 을 붙이지 않고 직접 정리한다. */
@SpringBootTest
@ActiveProfiles("test")
class AiQuotaServiceTest {

    /** 한국 시간 2026-12-27 23:59:59. */
    private static final Instant BEFORE_MIDNIGHT = Instant.parse("2026-12-27T14:59:59Z");
    private static final LocalDate DEC_27 = LocalDate.of(2026, 12, 27);

    @Autowired private AiQuotaService aiQuotaService;
    @Autowired private AiUsageRepository aiUsageRepository;
    @Autowired private UserRepository userRepository;
    @MockitoBean private Clock clock;

    private final List<Long> userIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        given(clock.instant()).willReturn(BEFORE_MIDNIGHT);
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAllById(userIds);
    }

    @Test
    @DisplayName("20번까지는 남은 횟수가 줄며 성공하고, 21번째는 막히며 저장된 횟수는 20에 머문다")
    void limit() {
        // given
        Long me = signUp("quota-me");

        // when & then
        for (int remaining = 19; remaining >= 0; remaining--) {
            assertThat(aiQuotaService.consume(me)).isEqualTo(remaining);
        }
        assertExceeded(me);
        assertExceeded(me);
        assertThat(aiUsageRepository.findUsedCount(me, DEC_27)).isEqualTo(20);
    }

    @Test
    @DisplayName("한국 시간 자정이 지나면 횟수가 새로 시작된다")
    void resetsAtKoreanMidnight() {
        // given: 27일에 다 썼다
        Long me = signUp("quota-midnight");
        for (int i = 0; i < 20; i++) aiQuotaService.consume(me);
        assertExceeded(me);

        // when: 1초 뒤 = 한국 28일 0시 (UTC 로는 아직 27일)
        given(clock.instant()).willReturn(BEFORE_MIDNIGHT.plusSeconds(1));

        // then
        assertThat(aiQuotaService.consume(me)).isEqualTo(19);
    }

    @Test
    @DisplayName("다른 사용자가 다 써도 내 횟수는 그대로다")
    void perUser() {
        // given
        Long other = signUp("quota-other");
        Long me = signUp("quota-mine");
        for (int i = 0; i < 20; i++) aiQuotaService.consume(other);

        // when & then
        assertThat(aiQuotaService.consume(me)).isEqualTo(19);
    }

    @Test
    @DisplayName("첫 사용부터 동시에 30번 불러도 정확히 20번만 성공한다")
    void concurrent() throws Exception {
        // given
        Long me = signUp("quota-race");
        int success = 0;

        // when
        try (var pool = Executors.newFixedThreadPool(6)) {
            var start = new CountDownLatch(1);
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        aiQuotaService.consume(me);
                        return true;
                    } catch (BusinessException e) {
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED);
                        return false;
                    }
                }));
            }
            start.countDown();
            for (Future<Boolean> result : results) {
                if (result.get(20, TimeUnit.SECONDS)) success++;
            }
        }

        // then
        assertThat(success).isEqualTo(20);
        assertThat(aiUsageRepository.findUsedCount(me, DEC_27)).isEqualTo(20);
    }

    @Test
    @DisplayName("회원이 탈퇴하면 사용 횟수도 함께 지워진다")
    void deletedWithUser() {
        // given
        Long me = signUp("quota-leave");
        aiQuotaService.consume(me);

        // when
        userRepository.deleteById(me);

        // then
        assertThat(aiUsageRepository.findById(new AiUsage.Id(me, DEC_27))).isEmpty();
    }

    private Long signUp(String name) {
        Long id = userRepository.save(User.ofGoogle(name, name + "@example.com")).getId();
        userIds.add(id);
        return id;
    }

    private void assertExceeded(Long userId) {
        assertThatThrownBy(() -> aiQuotaService.consume(userId))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED));
    }
}
