package com.baljaguk.ybsy.domain.semester.controller;

import com.baljaguk.ybsy.domain.semester.dto.SemesterImportRequest;
import com.baljaguk.ybsy.domain.semester.dto.SemesterImportResponse;
import com.baljaguk.ybsy.domain.semester.dto.SemesterResponse;
import com.baljaguk.ybsy.domain.semester.dto.SemesterSettingsRequest;
import com.baljaguk.ybsy.domain.semester.dto.SemesterSettingsResponse;
import com.baljaguk.ybsy.domain.semester.service.SemesterImportService;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학기", description = "학기 목록 · 학기 설정 · 학기 전환 · 다음 학기 시작")
@RestController
@RequestMapping("/semesters")
@RequiredArgsConstructor
public class SemesterController {

    private final SemesterService semesterService;
    private final SemesterImportService semesterImportService;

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
            summary = "지금 학기 설정 수정",
            description = """
                    온보딩·설정 화면의 학기 설정(개강일·요일별 시간·시험 주차·공부 성향)을 한꺼번에 저장한다. 모든 칸이 필수다.
                    규칙: 요일별 0~24시간·한 주 합계 1시간 이상, 시험 주차 1~16·중간고사 < 기말고사, 공부 성향 steady·normal·cram.
                    개강일이 바뀌면 날짜 기반 계획의 주차를 다시 계산한다. 완전히 벗어난 계획은 유지하고 outsidePlanCount로 알린다.""")
    @PutMapping("/current")
    public SemesterSettingsResponse updateCurrentSettings(@Parameter(hidden = true) @CurrentUserId Long userId,
                                                  @Valid @RequestBody SemesterSettingsRequest request) {
        return semesterService.updateCurrentSettings(userId, request);
    }

    @Operation(
            summary = "다음 학기 시작",
            description = """
                    새 학기를 만들어 지금 학기로 바꾼다. 시험 주차·공부 성향·요일별 시간은 지금 학기에서 이어 쓰고 개강일만 비운다.
                    떠나는 학기가 설정도 안 끝낸 빈 학기면 지운다. 응답은 새 학기(개강일 null)이고, 프론트는 온보딩(학기 설정)으로 보낸다.""")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SemesterResponse startNextSemester(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return semesterService.startNextSemester(userId);
    }

    @Operation(
            summary = "학기 파일 불러오기",
            description = """
                    회고 화면에서 내려받은 .json 내용을 file 에 그대로 넣어 보낸다. 파일의 계획을 지금 학기에 추가하고, 있던 계획은 지우지 않는다.
                    날짜는 비우고 주차만 옮긴다. custom 계획은 내 유형이 생기기 전까지 activity 로 들어간다.
                    withSettings 가 true 면 시험 주차와 요일별 시간(파일에 있을 때)도 바꾼다. 개강일·공부 성향은 그대로다.
                    하나라도 실패하면 아무것도 저장하지 않는다.
                    오류: 400 INVALID_INPUT(파일 형식) · 409 PLAN_LIMIT_EXCEEDED(합쳐서 30개 초과) · 409 PLAN_TITLE_DUPLICATED(같은 제목).""")
    @PostMapping("/current/import")
    public SemesterImportResponse importFile(@Parameter(hidden = true) @CurrentUserId Long userId,
                                             @Valid @RequestBody SemesterImportRequest request) {
        return semesterImportService.importFile(userId, request);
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
