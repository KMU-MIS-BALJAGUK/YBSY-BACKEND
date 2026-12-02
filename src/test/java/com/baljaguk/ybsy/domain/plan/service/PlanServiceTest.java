package com.baljaguk.ybsy.domain.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlanServiceTest {

    @Mock
    private PlanRepository planRepository;

    @Mock
    private PlanContextProvider planContextProvider;

    @InjectMocks
    private PlanService planService;

    private final PlanContext context = new PlanContext(7L, 12L, LocalDate.of(2026, 3, 2));

    @BeforeEach
    void setUp() {
        lenient().when(planContextProvider.getCurrentContext()).thenReturn(context);
        lenient().when(planContextProvider.getCurrentContextForPlanCreation()).thenReturn(context);
    }

    @Test
    @DisplayName("현재 사용자의 현재 학기 계획만 조회한다")
    void returnsPlansForCurrentSemester() {
        when(planRepository.findAllByUserIdAndSemesterIdOrderByStartWeekAscIdAsc(7L, 12L))
                .thenReturn(List.of());

        assertThat(planService.getPlans()).isEmpty();

        verify(planRepository).findAllByUserIdAndSemesterIdOrderByStartWeekAscIdAsc(7L, 12L);
    }

    @Test
    @DisplayName("날짜 기반 계획을 개강일부터 계산한 주차로 저장한다")
    void createsPlanFromDatesAndSetsSemesterId() {
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(0L);
        when(planRepository.existsByUserIdAndSemesterIdAndTitle(7L, 12L, "자료구조")).thenReturn(false);
        when(planRepository.save(any(Plan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        planService.createPlan(new PlanCreateRequest(
                "자료구조", PlanType.CLASS, 3, PlanLoadLevel.NORMAL,
                null, null, LocalDate.of(2026, 3, 9), LocalDate.of(2026, 4, 19),
                new BigDecimal("4.5"), PlanPriority.IMPORTANT, null, false, false, List.of(1, 3)));

        ArgumentCaptor<Plan> planCaptor = ArgumentCaptor.forClass(Plan.class);
        verify(planRepository).save(planCaptor.capture());
        Plan savedPlan = planCaptor.getValue();
        assertThat(savedPlan.getUserId()).isEqualTo(7L);
        assertThat(savedPlan.getSemesterId()).isEqualTo(12L);
        assertThat(savedPlan.getStartWeek()).isEqualTo(2);
        assertThat(savedPlan.getEndWeek()).isEqualTo(7);
    }

    @Test
    @DisplayName("학기 계획이 30개면 추가를 거절한다")
    void rejectsPlanWhenSemesterLimitReached() {
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(30L);

        assertThatThrownBy(() -> planService.createPlan(weeklyRequest()))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("같은 학기의 중복된 계획 이름을 거절한다")
    void rejectsDuplicateTitleInSemester() {
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(1L);
        when(planRepository.existsByUserIdAndSemesterIdAndTitle(7L, 12L, "자료구조")).thenReturn(true);

        assertThatThrownBy(() -> planService.createPlan(weeklyRequest()))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_TITLE_DUPLICATED);
    }

    private PlanCreateRequest weeklyRequest() {
        return new PlanCreateRequest(
                "자료구조", PlanType.CLASS, 3, PlanLoadLevel.NORMAL,
                1, 16, null, null, new BigDecimal("4.5"), PlanPriority.IMPORTANT,
                null, false, false, null);
    }
}
