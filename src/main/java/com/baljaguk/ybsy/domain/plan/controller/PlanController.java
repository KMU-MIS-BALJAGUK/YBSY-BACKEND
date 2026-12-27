package com.baljaguk.ybsy.domain.plan.controller;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
            시작·종료 주차 또는 날짜 한 쌍을 입력합니다. 날짜와 주차를 함께 보내면 서로 일치해야 합니다. 요일은 월요일 0부터 일요일 6까지입니다.
            수업은 학점이 필수이며 시험 없음과 특정 시험만 보기를 함께 지정할 수 없습니다.
            같은 학기에 같은 제목은 한 번만, 총 30개까지 등록할 수 있습니다.
            내 유형은 type을 custom으로 하고 categoryId를 지정합니다. categoryId가 없으면 "기타"입니다. 없거나 남의 유형이면 404 CATEGORY_NOT_FOUND입니다.
            """)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlanResponse create(@Parameter(hidden = true) @CurrentUserId Long userId,
                               @Valid @RequestBody PlanCreateRequest request) {
        return planService.create(userId, request);
    }
    @Operation(summary = "계획 한 건 조회")
    @GetMapping("/{id}")
    public PlanResponse get(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id) {
        return planService.get(userId, id);
    }

    @Operation(summary = "시간표 계획 일괄 등록", description = "전체가 한 트랜잭션으로 등록됩니다. 날짜와 주차를 함께 보내면 날짜로 계산한 주차와 같아야 합니다.")
    @PostMapping("/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PlanResponse> bulk(@Parameter(hidden = true) @CurrentUserId Long userId, @Valid @RequestBody PlanBulkCreateRequest request) {
        return planService.createBulk(userId, request);
    }

    @Operation(summary = "계획 수정", description = "변경할 필드만 보냅니다. 기간은 시작·끝 한 쌍을 보냅니다. type을 custom이 아닌 값으로 바꾸면 내 유형 연결은 풀립니다. 날짜와 주차를 함께 보내면 날짜로 계산한 주차와 같아야 합니다.")
    @PatchMapping("/{id}")
    public PlanResponse update(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody PlanUpdateRequest request) {
        return planService.update(userId, id, request);
    }

    @Operation(summary = "계획 중단")
    @PostMapping("/{id}/stop")
    public PlanResponse stop(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id) { return planService.stop(userId, id); }

    @Operation(summary = "계획 다시 시작")
    @PostMapping("/{id}/restart")
    public PlanResponse restart(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id) { return planService.restart(userId, id); }

    @Operation(summary = "계획 삭제", description = "학습 기록 삭제 연동은 기록 도메인 구현 후 적용합니다.")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id) { planService.delete(userId, id); }

}
