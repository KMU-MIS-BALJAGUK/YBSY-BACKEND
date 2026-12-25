package com.baljaguk.ybsy.domain.plan.entity;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.global.error.BusinessException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlanTest {
    @ParameterizedTest
    @ValueSource(ints = {0, 13})
    @DisplayName("수업 학점이 1~12 범위를 벗어나면 생성하지 못한다")
    void credits(int value) {
        assertThatThrownBy(() -> course(value, false, List.of())).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("시험 없음과 중간만은 함께 지정할 수 없다")
    void incompatibleExams() {
        assertThatThrownBy(() -> course(3, true, List.of())).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("요일을 중복 지정하면 거절한다")
    void duplicateDays() {
        assertThatThrownBy(() -> course(3, false, List.of(2, 2))).isInstanceOf(BusinessException.class);
    }

    private Plan course(int credits, boolean noExam, List<Integer> days) {
        return Plan.create(1L, 2L, "수업", PlanType.CLASS, credits, null,
                new PlanPeriod(1, 16, null, null), BigDecimal.ONE, PlanPriority.HIGH, noExam, ExamOnly.MIDTERM, days);
    }
}
