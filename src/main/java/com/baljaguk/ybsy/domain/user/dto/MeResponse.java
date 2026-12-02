package com.baljaguk.ybsy.domain.user.dto;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record MeResponse(
        @Schema(description = "사용자 id")
        Long id,

        @Schema(description = "Google 계정 이메일")
        String email,

        @Schema(description = "표시 이름. 정하지 않았으면 null", nullable = true)
        String displayName,

        @Schema(description = "개인정보 수집·이용 동의 시각(UTC). null 이면 아직 동의 전이라 온보딩으로 보낸다", nullable = true)
        Instant privacyAgreedAt,

        @Schema(description = "데모 계정 여부. 데모 계정은 회원 탈퇴가 막혀 있다")
        boolean demo
) {

    public static MeResponse of(User user, Profile profile) {
        return new MeResponse(user.getId(), user.getEmail(), profile.getDisplayName(),
                profile.getPrivacyAgreedAt(), user.isDemo());
    }
}
