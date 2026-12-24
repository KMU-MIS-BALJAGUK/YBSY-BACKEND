package com.baljaguk.ybsy.domain.auth.service;

import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 만료된 Refresh 토큰을 하루 한 번 지운다.
 * 재발급할 때마다 새 행이 생기고 쓴 행도 남아서(재사용 감지용), 지우지 않으면 테이블이 계속 커진다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RefreshTokenCleanupJob {

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul") // 매일 새벽 4시 (한국 시간)
    @Transactional
    public void deleteExpired() {
        int deleted = refreshTokenRepository.deleteAllExpired(clock.instant());
        log.info("만료된 Refresh 토큰 정리: {}개", deleted);
    }
}
