package com.baljaguk.ybsy.domain.studylog.controller;

import com.baljaguk.ybsy.domain.studylog.dto.StudyLogResponse;
import com.baljaguk.ybsy.domain.studylog.dto.StudyLogSaveRequest;
import com.baljaguk.ybsy.domain.studylog.service.StudyLogService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학습 기록", description = "현재 학기에 실제로 공부한 시간")
@RestController
@RequestMapping("/logs")
@RequiredArgsConstructor
public class StudyLogController {

    private final StudyLogService studyLogService;

    @Operation(summary = "기록 목록", description = "날짜순. from·to 는 양 끝을 포함하고 각각 생략할 수 있다. 둘 다 생략하면 지금 학기 전체를 준다.")
    @GetMapping
    public List<StudyLogResponse> list(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "시작일", example = "2026-09-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "종료일", example = "2026-09-07")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return studyLogService.list(userId, from, to);
    }

    @Operation(
            summary = "기록 저장",
            description = """
                    같은 날 같은 일의 기록은 한 줄이다. 있으면 시간을 덮어쓰고 없으면 새로 만든다(둘 다 200).
                    planId 와 certificateId 중 하나만 보낸다. 0시간은 "그날 하지 않음"이고, 계획대로 되돌리려면 기록을 삭제한다.
                    지금 학기의 내 계획이나 볼 수 있는 자격증이 아니면 404.""")
    @PutMapping
    public StudyLogResponse save(@Parameter(hidden = true) @CurrentUserId Long userId,
                                 @Valid @RequestBody StudyLogSaveRequest request) {
        return studyLogService.save(userId, request);
    }

    @Operation(summary = "기록 삭제")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long id) {
        studyLogService.delete(userId, id);
    }
}
