package com.baljaguk.ybsy.domain.certificate.controller;

import com.baljaguk.ybsy.domain.certificate.dto.CertificateResponse;
import com.baljaguk.ybsy.domain.certificate.service.CertificateService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "자격증", description = "자격증 시험 회차 조회")
@RestController
@RequestMapping("/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService certificateService;

    @Operation(summary = "자격증 목록 검색", description = """
            공용 회차와 내가 직접 추가한 회차를 학기와 무관하게 이름·시험일 순으로 반환합니다.
            검색어가 없거나 공백이면 전체 목록을 반환합니다. 접수 마감 회차도 포함합니다.
            미확인·예상 회차도 저장된 날짜를 반환하며 확정 여부는 scheduleStatus로 구분합니다.
            unverified는 공식 확인 필요, estimated는 예상 일정으로 표시하세요. 공용 회차의 접수 기간 확정 여부는 registrationVerified로 판단합니다.
            verified인 단일 시험일만 확정 D-day로 표시하고, sourceUrl이 있으면 시행 기관 공고 링크를 표시합니다.
            일정과 함께 “최종 일정은 시행 기관에서 확인하세요.” 문구를 표시합니다.
            """)
    @GetMapping
    public List<CertificateResponse> search(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "자격증 이름의 일부") @RequestParam(name = "q", required = false) String query) {
        return certificateService.search(userId, query);
    }
}
