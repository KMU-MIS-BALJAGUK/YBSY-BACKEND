package com.baljaguk.ybsy.global.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각을 주는 {@link Clock}. 코드에서 {@code Instant.now()} 대신 이것을 주입받아 쓴다.
 * 테스트에서는 고정된 시각의 Clock 으로 바꿔 "30분 뒤 만료" 같은 상황을 재현할 수 있다.
 */
@Configuration
public class ClockConfig {

    /** MySQL DATETIME(6) 이 저장하는 가장 작은 단위 = 1마이크로초. */
    static final Duration DB_PRECISION = Duration.ofNanos(1_000);

    /**
     * 시각을 마이크로초 단위로 잘라서 준다.
     *
     * <p>Java 시계는 Windows 에서 0.1마이크로초까지 잰다. 그런데 MySQL {@code DATETIME(6)} 은 마이크로초까지만 저장하고
     * 나머지는 <b>반올림</b>한다. 자르지 않으면 "방금 저장한 동의 시각"을 응답할 때와 DB 에서 다시 읽을 때 값이 달라진다
     * (예: 응답 .2078428 → 저장 .207843). 처음부터 DB 와 같은 단위로 만들면 두 값이 항상 같다.
     */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), DB_PRECISION);
    }
}
