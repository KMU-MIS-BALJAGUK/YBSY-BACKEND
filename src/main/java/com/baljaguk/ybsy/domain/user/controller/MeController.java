package com.baljaguk.ybsy.domain.user.controller;

import com.baljaguk.ybsy.domain.auth.controller.RefreshTokenCookies;
import com.baljaguk.ybsy.domain.user.dto.MeResponse;
import com.baljaguk.ybsy.domain.user.dto.MeUpdateRequest;
import com.baljaguk.ybsy.domain.user.service.UserService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 정보", description = "프로필 조회 · 수정 · 회원 탈퇴")
@RestController
@RequestMapping("/me")
@RequiredArgsConstructor
public class MeController {

    private final UserService userService;
    private final RefreshTokenCookies refreshTokenCookies;

    @Operation(summary = "내 정보 조회", description = "privacyAgreedAt 이 null 이면 온보딩(동의)이 필요하다.")
    @GetMapping
    public MeResponse getMe(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return userService.getMe(userId);
    }

    @Operation(summary = "내 정보 수정", description = "보낸 칸만 바뀐다. 동의는 true 만 보낼 수 있고, 처음 동의한 시각이 유지된다.")
    @PatchMapping
    public MeResponse updateMe(@Parameter(hidden = true) @CurrentUserId Long userId,
                               @Valid @RequestBody MeUpdateRequest request) {
        return userService.updateMe(userId, request);
    }

    @Operation(summary = "회원 탈퇴", description = "모든 데이터를 바로 삭제한다. 데모 계정은 403. 성공하면 Refresh 쿠키도 지운다.")
    @DeleteMapping
    public ResponseEntity<Void> deleteMe(@Parameter(hidden = true) @CurrentUserId Long userId) {
        userService.deleteMe(userId);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.expire().toString())
                .build();
    }
}
