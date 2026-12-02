package com.baljaguk.ybsy.domain.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlanServiceTest {

    @Mock
    private PlanRepository planRepository;

    @Mock
    private PlanContextProvider planContextProvider;

    @Mock
    private PlanStudyLogCleaner planStudyLogCleaner;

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
    @DisplayName("본인 소유의 현재 학기 계획을 단건 조회한다")
    void returnsPlanForCurrentUserAndSemester() {
        Plan plan = plan(12L, "자료구조");
        when(planRepository.findByIdAndUserIdAndSemesterId(12L, 7L, 12L)).thenReturn(Optional.of(plan));

        PlanResponse response = planService.getPlan(12L);

        assertThat(response.title()).isEqualTo("자료구조");
        verify(planRepository).findByIdAndUserIdAndSemesterId(12L, 7L, 12L);
    }

    @Test
    @DisplayName("다른 사용자의 계획은 찾을 수 없어 404 오류가 난다")
    void returnsNotFoundForPlanOutsideCurrentOwnership() {
        when(planRepository.findByIdAndUserIdAndSemesterId(99L, 7L, 12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> planService.getPlan(99L))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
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

    @Test
    @DisplayName("수정 요청에 포함된 계획 필드만 변경한다")
    void updatesPlanFields() {
        Plan plan = plan(12L, "자료구조");
        when(planRepository.findByIdAndUserIdAndSemesterId(12L, 7L, 12L)).thenReturn(Optional.of(plan));
        when(planRepository.existsByUserIdAndSemesterIdAndTitleAndIdNot(7L, 12L, "자료구조 심화", 12L))
                .thenReturn(false);

        PlanResponse response = planService.updatePlan(12L, new PlanUpdateRequest(
                "자료구조 심화", null, null, null, null, null, null, null,
                null, null, null, null, null, null, null));

        assertThat(response.title()).isEqualTo("자료구조 심화");
        assertThat(response.startWeek()).isEqualTo(1);
        assertThat(response.endWeek()).isEqualTo(16);
    }

    @Test
    @DisplayName("계획을 그만두고 다시 시작하면 stopped_at 상태가 바뀐다")
    void stopsAndRestartsPlan() {
        Plan plan = plan(12L, "자료구조");
        when(planRepository.findByIdAndUserIdAndSemesterId(12L, 7L, 12L)).thenReturn(Optional.of(plan));

        PlanResponse stopped = planService.stopPlan(12L);
        PlanResponse restarted = planService.restartPlan(12L);

        assertThat(stopped.stoppedAt()).isNotNull();
        assertThat(restarted.stoppedAt()).isNull();
    }

    @Test
    @DisplayName("계획 삭제 전에 해당 계획의 학습 기록을 정리한다")
    void deletesStudyLogsBeforePlan() {
        Plan plan = plan(12L, "자료구조");
        when(planRepository.findByIdAndUserIdAndSemesterId(12L, 7L, 12L)).thenReturn(Optional.of(plan));

        planService.deletePlan(12L);

        InOrder deletionOrder = inOrder(planStudyLogCleaner, planRepository);
        deletionOrder.verify(planStudyLogCleaner).deleteByPlanIdAndUserIdAndSemesterId(12L, 7L, 12L);
        deletionOrder.verify(planRepository).delete(plan);
    }

    @Test
    @DisplayName("시간표 계획을 여러 건 추가한다")
    void createsPlansInBulk() {
        List<PlanCreateRequest> requests = List.of(weeklyRequest("자료구조"), weeklyRequest("운영체제"));
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(0L);
        when(planRepository.existsByUserIdAndSemesterIdAndTitle(7L, 12L, "자료구조")).thenReturn(false);
        when(planRepository.existsByUserIdAndSemesterIdAndTitle(7L, 12L, "운영체제")).thenReturn(false);
        when(planRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<PlanResponse> responses = planService.createPlans(new PlanBulkCreateRequest(requests));

        assertThat(responses).hasSize(2);
        verify(planRepository).saveAll(any());
    }

    @Test
    @DisplayName("묶음 추가 후 계획이 30개를 넘으면 전체 요청을 거절한다")
    void rejectsBulkCreationThatExceedsSemesterLimit() {
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(29L);
        PlanBulkCreateRequest request = new PlanBulkCreateRequest(
                List.of(weeklyRequest("자료구조"), weeklyRequest("운영체제")));

        assertThatThrownBy(() -> planService.createPlans(request))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("묶음 요청 안에 같은 계획 이름이 있으면 거절한다")
    void rejectsDuplicateNamesInsideBulkRequest() {
        when(planRepository.countByUserIdAndSemesterId(7L, 12L)).thenReturn(0L);
        PlanBulkCreateRequest request = new PlanBulkCreateRequest(
                List.of(weeklyRequest("자료구조"), weeklyRequest("자료구조")));

        assertThatThrownBy(() -> planService.createPlans(request))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.PLAN_TITLE_DUPLICATED);
    }

    private PlanCreateRequest weeklyRequest() {
        return weeklyRequest("자료구조");
    }

    private PlanCreateRequest weeklyRequest(String title) {
        return new PlanCreateRequest(
                title, PlanType.CLASS, 3, PlanLoadLevel.NORMAL,
                1, 16, null, null, new BigDecimal("4.5"), PlanPriority.IMPORTANT,
                null, false, false, null);
    }

    private Plan plan(long semesterId, String title) {
        return Plan.create(
                7L, semesterId, title, PlanType.CLASS, 3, PlanLoadLevel.NORMAL,
                1, 16, null, null, new BigDecimal("4.5"), PlanPriority.IMPORTANT,
                null, false, false, null);
    }
}
