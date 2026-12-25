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
    @DisplayName("학기와 겹치지 않는 날짜는 거절한다")
    void outside() {
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, null, null, start.minusDays(2), start.minusDays(1)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, null, null, start.plusDays(112), start.plusDays(113)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("날짜와 주차가 일치하지 않거나 개강일이 없으면 거절한다")
    void ambiguous() {
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(start, 1, 2, start, start))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> PlanWeekCalculator.resolve(null, null, null, start, start))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("학기와 일부 겹친 날짜는 보존하고 주차를 1~16으로 제한한다")
    void clipped() {
        var period = PlanWeekCalculator.resolve(start, 1, 16, start.minusDays(3), start.plusDays(115));
        assertThat(period.startWeek()).isEqualTo(1);
        assertThat(period.endWeek()).isEqualTo(16);
        assertThat(period.startDate()).isEqualTo(start.minusDays(3));
        assertThat(period.endDate()).isEqualTo(start.plusDays(115));
    }
}
