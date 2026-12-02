package com.baljaguk.ybsy.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClockConfigTest {

    @Test
    @DisplayName("시계는 마이크로초 단위로 잘린 시각을 준다 (MySQL DATETIME(6) 과 같은 정밀도)")
    void microsecondPrecision() {
        Clock clock = new ClockConfig().clock();

        for (int i = 0; i < 1_000; i++) {
            Instant now = clock.instant();
            assertThat(now.getNano() % 1_000).isZero(); // 마이크로초 아래 자릿수가 없다
        }
    }
}
