package com.baljaguk.ybsy.domain.ai.service;

import com.baljaguk.ybsy.domain.ai.repository.AiUsageRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** AI 추천 하루 횟수 제한 (FR-10-2, 원본 consume_ai_quota). Claude 비용이 끝없이 나가지 않게 막는다. */
@Service
@RequiredArgsConstructor
public class AiQuotaService {

    public static final int DAILY_LIMIT = 20;
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final AiUsageRepository aiUsageRepository;
    private final Clock clock;

    /**
     * 오늘 횟수를 1 쓰고 남은 횟수를 돌려준다. 한도를 넘으면 예외로 롤백되어 저장된 횟수는 20에 머문다.
     *
     * <p>Claude 를 부르기 <b>전에</b> 이 트랜잭션을 끝낸다. 그래야 답을 기다리는 몇 초 동안 DB 연결과 잠금을 잡지 않는다.
     */
    @Transactional
    public int consume(Long userId) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), KOREA);
        aiUsageRepository.increase(userId, today);
        int used = aiUsageRepository.findUsedCount(userId, today);
        if (used > DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.AI_QUOTA_EXCEEDED);
        }
        return DAILY_LIMIT - used;
    }
}
