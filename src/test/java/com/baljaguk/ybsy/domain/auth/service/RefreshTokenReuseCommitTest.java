package com.baljaguk.ybsy.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 재사용 감지 시 "모두 폐기"가 예외를 던진 뒤에도 실제로 커밋되는지 확인한다.
 *
 * <p>일부러 {@code @Transactional} 을 붙이지 않았다. 붙이면 테스트 전체가 트랜잭션 하나로 묶여,
 * 서비스 쪽에서 롤백이 예약돼도 테스트가 끝나기 전에는 바뀐 값이 그대로 보여서 이 버그를 잡지 못한다.
 * 대신 테스트가 끝나면 직접 지운다.
 */
@SpringBootTest
@ActiveProfiles("test")
class RefreshTokenReuseCommitTest {

    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private UserRepository userRepository;

    @AfterEach
    void cleanUp() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @DisplayName("재사용을 감지해 401 을 던져도, 그 사용자 토큰을 모두 폐기한 결과는 DB 에 남는다")
    void revokeAllIsCommitted() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        String stolen = refreshTokenService.issue(user).value();
        String otherDevice = refreshTokenService.issue(user).value();
        refreshTokenService.rotate(stolen);

        // when
        assertThatThrownBy(() -> refreshTokenService.rotate(stolen)).isInstanceOf(BusinessException.class);

        // then: 새 트랜잭션에서 다시 읽어도 폐기돼 있다
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(otherDevice))
                .orElseThrow().isRevoked()).isTrue();
    }
}
