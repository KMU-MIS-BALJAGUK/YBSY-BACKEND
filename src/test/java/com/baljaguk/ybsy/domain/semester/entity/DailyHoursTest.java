package com.baljaguk.ybsy.domain.semester.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 요일별 시간 규칙 (원본 daily_hours CHECK + available_hours 1~168). Spring 없이 도는 단위 테스트. */
class DailyHoursTest {

    @Test
    @DisplayName("한 주 합계는 7일을 더한 값이다")
    void total() {
        assertThat(new DailyHours(6, 6, 6, 6, 6, 10, 10).total()).isEqualTo(50);
    }

    @Test
    @DisplayName("하루 24시간을 넘거나 음수면 거부한다")
    void rejectOutOfRange() {
        assertThatThrownBy(() -> new DailyHours(25, 0, 0, 0, 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DailyHours(-1, 5, 0, 0, 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("한 주 합계가 0시간이면 거부하고, 1시간이면 받는다")
    void rejectZeroTotal() {
        assertThatThrownBy(() -> new DailyHours(0, 0, 0, 0, 0, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new DailyHours(0, 0, 0, 0, 0, 0, 1).total()).isEqualTo(1);
    }
}
