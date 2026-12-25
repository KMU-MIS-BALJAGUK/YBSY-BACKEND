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

        @Schema(description = "개인정보 수집·이용 동의 시각(UTC). null 이면 아직 동의 전", nullable = true)
        Instant privacyAgreedAt,

        @Schema(description = "데모 계정 여부. 데모 계정은 회원 탈퇴가 막혀 있다")
        boolean demo,

        @Schema(description = """
                온보딩을 마쳤는지. false 면 /onboarding 으로 보낸다.
                개인정보 동의 + 지금 학기의 개강일·요일별 시간이 모두 있어야 true. 새 학기로 바꾸면 다시 false 가 될 수 있다""")
        boolean onboardingCompleted
) {

    public static MeResponse of(User user, Profile profile, boolean semesterReady) {
        return new MeResponse(user.getId(), user.getEmail(), profile.getDisplayName(),
                profile.getPrivacyAgreedAt(), user.isDemo(),
                profile.hasAgreedPrivacy() && semesterReady);
    }
}
