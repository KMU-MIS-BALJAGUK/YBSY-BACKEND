package com.baljaguk.ybsy.domain.certificate.controller;

import com.baljaguk.ybsy.domain.certificate.dto.*;
import com.baljaguk.ybsy.domain.certificate.service.UserCertificateService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "선택한 자격증", description = "현재 학기의 자격증 회차")
@RestController
@RequestMapping("/me/certificates")
@RequiredArgsConstructor
public class UserCertificateController {
    private final UserCertificateService service;
    @GetMapping
    @Operation(summary = "현재 학기에 선택한 자격증 목록")
    public List<UserCertificateResponse> list(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return service.list(userId);
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "자격증 회차 선택", description = "공식 확인된 공용 회차의 접수 마감일이 지나면 선택할 수 없습니다. 직접 추가 회차는 마감 후에도 선택할 수 있습니다. 미확인 일정은 확정으로 표시하면 안 됩니다.")
    public UserCertificateResponse create(@Parameter(hidden = true) @CurrentUserId Long userId,
                                          @Valid @RequestBody UserCertificateCreateRequest request) {
        return service.create(userId, request);
    }
    @PatchMapping("/{certificateId}")
    @Operation(summary = "준비 기간과 주당 학습 시간 수정")
    public UserCertificateResponse update(@Parameter(hidden = true) @CurrentUserId Long userId,
                                          @PathVariable Long certificateId,
                                          @Valid @RequestBody UserCertificateUpdateRequest request) {
        return service.update(userId, certificateId, request);
    }
    @DeleteMapping("/{certificateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "현재 학기의 자격증 선택 해제")
    public void delete(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long certificateId) {
        service.delete(userId, certificateId);
    }
}
