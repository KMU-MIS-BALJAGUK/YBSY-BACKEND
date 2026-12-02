package com.baljaguk.ybsy.domain.semester.controller;

import com.baljaguk.ybsy.domain.semester.dto.SemesterResponse;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학기", description = "학기 목록 · 학기 전환")
@RestController
@RequestMapping("/semesters")
@RequiredArgsConstructor
public class SemesterController {

    private final SemesterService semesterService;

    @Operation(
            summary = "내 학기 목록",
            description = """
                    개강일 순, 개강일이 없는(설정 중인) 학기는 맨 뒤. current 가 true 인 학기가 지금 보고 있는 학기다.
                    화면의 학기 고르기 메뉴는 학기가 2개 이상일 때만 보여 준다.""")
    @GetMapping
    public List<SemesterResponse> getMySemesters(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return semesterService.getMySemesters(userId);
    }

    @Operation(
            summary = "학기 전환",
            description = """
                    지금 보고 있는 학기를 바꾼다. 떠나는 학기가 설정도 안 끝낸 빈 학기면 지운다.
                    없거나 남의 학기면 404 SEMESTER_NOT_FOUND. 성공하면 프론트는 화면을 새로 연다(캐시가 남지 않게).""")
    @PostMapping("/{semesterId}/switch")
    public ResponseEntity<Void> switchSemester(@Parameter(hidden = true) @CurrentUserId Long userId,
                                               @PathVariable Long semesterId) {
        semesterService.switchSemester(userId, semesterId);
        return ResponseEntity.noContent().build();
    }
}
