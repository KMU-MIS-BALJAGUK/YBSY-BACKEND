package com.baljaguk.ybsy.domain.plan.controller;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Plans", description = "현재 학기의 계획 관리")
@RestController
@RequestMapping("/plans")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @Operation(summary = "현재 학기 계획 목록 조회")
    @GetMapping
    public List<PlanResponse> getPlans() {
        return planService.getPlans();
    }

    @Operation(summary = "계획 단건 조회")
    @GetMapping("/{planId}")
    public PlanResponse getPlan(@PathVariable long planId) {
        return planService.getPlan(planId);
    }

    @Operation(summary = "계획 단건 추가")
    @PostMapping
    public ResponseEntity<PlanResponse> createPlan(@Valid @RequestBody PlanCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.createPlan(request));
    }

    @Operation(summary = "여러 계획 추가")
    @PostMapping("/bulk")
    public ResponseEntity<List<PlanResponse>> createPlans(@Valid @RequestBody PlanBulkCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.createPlans(request));
    }

    @Operation(summary = "계획 수정")
    @PatchMapping("/{planId}")
    public PlanResponse updatePlan(
            @PathVariable long planId,
            @Valid @RequestBody PlanUpdateRequest request) {
        return planService.updatePlan(planId, request);
    }

    @Operation(summary = "계획 그만두기")
    @PostMapping("/{planId}/stop")
    public PlanResponse stopPlan(@PathVariable long planId) {
        return planService.stopPlan(planId);
    }

    @Operation(summary = "그만둔 계획 다시 시작")
    @PostMapping("/{planId}/restart")
    public PlanResponse restartPlan(@PathVariable long planId) {
        return planService.restartPlan(planId);
    }

    @Operation(summary = "계획 삭제")
    @DeleteMapping("/{planId}")
    public ResponseEntity<Void> deletePlan(@PathVariable long planId) {
        planService.deletePlan(planId);
        return ResponseEntity.noContent().build();
    }
}
