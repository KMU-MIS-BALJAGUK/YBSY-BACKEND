package com.baljaguk.ybsy.domain.plan.controller;

import com.baljaguk.ybsy.domain.plan.dto.OnboardingSaveRequest;
import com.baljaguk.ybsy.domain.plan.service.OnboardingService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "온보딩", description = "현재 학기의 온보딩 계획과 자격증 저장")
@RestController
@RequestMapping("/onboarding")
@RequiredArgsConstructor
public class OnboardingController {
    private final OnboardingService onboarding;

    @Operation(summary = "온보딩 계획·자격증 일괄 저장", description = "계획과 자격증은 요청당 각각 최대 30개이며, 모든 항목을 한 트랜잭션으로 저장하고 실패 시 전체 취소합니다.")
    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Parameter(hidden = true) @CurrentUserId Long userId,
                     @Valid @RequestBody OnboardingSaveRequest request) {
        onboarding.save(userId, request);
    }
}
