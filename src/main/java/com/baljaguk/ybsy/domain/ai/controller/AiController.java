package com.baljaguk.ybsy.domain.ai.controller;

import com.baljaguk.ybsy.domain.ai.dto.AiEstimateRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateResponse;
import com.baljaguk.ybsy.domain.ai.service.AiEstimateService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI", description = "AI 시간 추천")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiEstimateService aiEstimateService;

    @Operation(
            summary = "AI 시간 추천",
            description = """
                    설명 글을 보고 시간과 이유 한 문장을 추천한다. 저장하지 않는다. 답이 오기까지 최대 30초쯤 걸릴 수 있다.
                    kind=plan 은 계획 하나의 주당 시간(type 필수), kind=available 은 요일별로 쓸 수 있는 시간(monHours~sunHours).
                    하루 20회(한국 시간 자정에 초기화). Claude 호출이 실패해도 횟수는 줄고, 입력 오류(400)와 503(키 미설정)은 줄지 않는다.
                    오류: 429 AI_QUOTA_EXCEEDED(오늘 횟수 끝) · 429 AI_RATE_LIMITED(잠시 뒤 다시) · 422 AI_REFUSED(다르게 설명)
                    · 503 AI_UNAVAILABLE(직접 입력) · 502 AI_FAILED(잠시 뒤 다시).""")
    @PostMapping("/estimate")
    public AiEstimateResponse estimate(@Parameter(hidden = true) @CurrentUserId Long userId,
                                       @Valid @RequestBody AiEstimateRequest request) {
        return aiEstimateService.estimate(userId, request);
    }
}
