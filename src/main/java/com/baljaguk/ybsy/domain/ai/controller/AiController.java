package com.baljaguk.ybsy.domain.ai.controller;

import com.baljaguk.ybsy.domain.ai.dto.AiEstimateRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateResponse;
import com.baljaguk.ybsy.domain.ai.dto.AiTimetableRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiTimetableResponse;
import com.baljaguk.ybsy.domain.ai.service.AiEstimateService;
import com.baljaguk.ybsy.domain.ai.service.AiTimetableService;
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

@Tag(name = "AI", description = "AI 시간 추천·시간표 읽기")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiEstimateService aiEstimateService;
    private final AiTimetableService aiTimetableService;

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

    @Operation(
            summary = "AI 시간표 읽기",
            description = """
                    시간표 글(text)이나 캡처(image)에서 수업 이름·학점·시간을 읽는다. 저장하지 않는다. 사용자가 고친 뒤 POST /plans/bulk 로 저장한다.
                    image.data 는 base64 글자만 보낸다("data:image/jpeg;base64," 는 빼기). 긴 변 1600px 정도의 JPEG 로 줄여서 보내는 것을 권한다.
                    학점이나 시간이 안 보이면 null, 수업을 하나도 못 읽으면 빈 배열이다.
                    하루 20회를 /ai/estimate 와 같이 쓴다. 횟수가 줄어드는 조건과 오류 코드도 같다.""")
    @PostMapping("/timetable")
    public AiTimetableResponse timetable(@Parameter(hidden = true) @CurrentUserId Long userId,
                                         @Valid @RequestBody AiTimetableRequest request) {
        return aiTimetableService.read(userId, request);
    }
}
