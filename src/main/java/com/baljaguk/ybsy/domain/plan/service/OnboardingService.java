package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.certificate.service.CustomCertificateService;
import com.baljaguk.ybsy.domain.certificate.service.UserCertificateService;
import com.baljaguk.ybsy.domain.plan.dto.OnboardingCertificateRequest;
import com.baljaguk.ybsy.domain.plan.dto.OnboardingSaveRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OnboardingService {
    private final SemesterService semesters;
    private final PlanService plans;
    private final UserCertificateService selections;
    private final CustomCertificateService customCertificates;

    /** 프로필과 현재 학기를 먼저 잠그고 모든 저장을 한 트랜잭션에서 수행한다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void save(Long userId, OnboardingSaveRequest request) {
        semesters.lockCurrentForPlans(userId);
        for (PlanCreateRequest plan : request.plans()) plans.create(userId, normalizePeriod(plan));
        for (OnboardingCertificateRequest certificate : request.certificates()) {
            if (certificate.certificateId() != null) {
                selections.saveForOnboarding(userId, certificate.certificateId(), certificate.prepWeeks(), certificate.studyHours());
            } else {
                customCertificates.saveForOnboarding(userId, certificate.name(), certificate.examDate(),
                        certificate.prepWeeks(), certificate.studyHours());
            }
        }
    }

    /** 원본 온보딩은 주차와 날짜를 함께 보낸다. 날짜로 재계산해 정합성을 보장한다. */
    private PlanCreateRequest normalizePeriod(PlanCreateRequest p) {
        if (p.startWeek() == null || p.endWeek() == null || p.startDate() == null || p.endDate() == null) return p;
        return new PlanCreateRequest(p.title(), p.type(), p.credits(), p.loadLevel(), null, null,
                p.startDate(), p.endDate(), p.hoursPerWeek(), p.priority(), p.categoryId(), p.noExam(), p.examOnly(), p.studyDays());
    }
}
