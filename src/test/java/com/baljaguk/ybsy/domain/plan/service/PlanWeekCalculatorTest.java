package com.baljaguk.ybsy.domain.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.global.error.BusinessException;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PlanWeekCalculatorTest {
    private final LocalDate start = LocalDate.of(2026, 3, 2);

    @Test
    @DisplayName("개강일부터 112일간은 1~16주차에 포함된다")
    void inclusive() {
        var period = PlanWeekCalculator.resolve(start, null, null, start, start.plusDays(111));
        assertThat(period.startWeek()).isOne();
        assertThat(period.endWeek()).isEqualTo(16);
    }

    @Test
    @DisplayName("학기 밖의 날짜는 거절한다")
    void outside() {
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, null, null, start.minusDays(1), start))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, null, null, start, start.plusDays(112)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("날짜와 주차를 섞거나 개강일 없이 날짜를 지정할 수 없다")
    void ambiguous() {
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, 1, 2, start, start))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(null, null, null, start, start))
                .isInstanceOf(BusinessException.class);
    }
}
