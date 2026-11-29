package com.baljaguk.ybsy.global.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각을 주는 {@link Clock}. 코드에서 {@code Instant.now()} 대신 이것을 주입받아 쓴다.
 * 테스트에서는 고정된 시각의 Clock 으로 바꿔 "30분 뒤 만료" 같은 상황을 재현할 수 있다.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
