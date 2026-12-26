package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 학기 전환과 학습 기록에서 호출한다. PlanService와 SemesterService의 순환 의존을 피한다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlanQueryService {
    private final PlanRepository planRepository;

    public boolean hasPlans(Long userId, Long semesterId) {
        return planRepository.existsByUserIdAndSemesterId(userId, semesterId);
    }

    /** 이 사용자의 이 학기 계획인지. 학습 기록을 저장하기 전에 확인한다. */
    public boolean exists(Long userId, Long semesterId, Long planId) {
        return planRepository.findByIdAndUserIdAndSemesterId(planId, userId, semesterId).isPresent();
    }
}
