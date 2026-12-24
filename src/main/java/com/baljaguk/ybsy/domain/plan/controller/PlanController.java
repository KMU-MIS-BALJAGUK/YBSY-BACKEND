package com.baljaguk.ybsy.domain.plan.controller;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "계획", description = "현재 학기의 내 계획")
@RestController
@RequestMapping("/plans")
@RequiredArgsConstructor
public class PlanController {
    private final PlanService planService;

    @Operation(summary = "계획 목록", description = "유형별로 시작 주차가 빠른 순서로 반환합니다.")
    @GetMapping
    public List<PlanResponse> list(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return planService.list(userId);
    }

    @Operation(summary = "계획 한 건 추가", description = """
            시작·종료 주차 또는 날짜 한 쌍을 입력합니다. 요일은 월요일 0부터 일요일 6까지입니다.
            수업은 학점이 필수이며 시험 없음과 특정 시험만 보기를 함께 지정할 수 없습니다.
            같은 학기에 같은 제목은 한 번만, 총 30개까지 등록할 수 있습니다. 내 유형은 연동 전입니다.
            """)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlanResponse create(@Parameter(hidden = true) @CurrentUserId Long userId,
                               @Valid @RequestBody PlanCreateRequest request) {
        return planService.create(userId, request);
    }
}
