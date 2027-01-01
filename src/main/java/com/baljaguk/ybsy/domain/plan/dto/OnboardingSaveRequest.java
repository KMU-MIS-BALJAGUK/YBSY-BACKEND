package com.baljaguk.ybsy.domain.plan.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 온보딩에서 확정한 계획과 자격증을 한 번에 저장한다. */
public record OnboardingSaveRequest(
        @NotNull @Size(max = 30) List<@NotNull @Valid PlanCreateRequest> plans,
        @NotNull @Size(max = 30) List<@NotNull @Valid OnboardingCertificateRequest> certificates) {
}
