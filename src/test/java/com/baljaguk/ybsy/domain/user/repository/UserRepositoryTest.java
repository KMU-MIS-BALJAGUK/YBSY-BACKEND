package com.baljaguk.ybsy.domain.user.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Test
    @DisplayName("Google sub 로 사용자를 찾을 수 있다")
    void findByGoogleSub() {
        // given
        userRepository.save(User.ofGoogle("sub-1", "a@example.com"));

        // when & then
        assertThat(userRepository.findByGoogleSub("sub-1")).isPresent();
        assertThat(userRepository.findByGoogleSub("sub-2")).isEmpty();
    }

    @Test
    @DisplayName("데모 계정은 이메일로 찾을 수 있다")
    void findDemoByEmail() {
        // given
        userRepository.save(User.ofDemo("demo1@hakgi.test"));

        // when & then
        assertThat(userRepository.findByEmail("demo1@hakgi.test")).isPresent();
    }

    @Test
    @DisplayName("사용자 id 로 그 사용자의 프로필만 찾는다")
    void findProfileByUserId() {
        // given
        User me = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        User other = userRepository.save(User.ofGoogle("sub-2", "b@example.com"));
        Profile myProfile = profileRepository.save(Profile.createFor(me));
        profileRepository.save(Profile.createFor(other));

        // when & then
        assertThat(profileRepository.findByUserId(me.getId()))
                .get()
                .extracting(Profile::getId)
                .isEqualTo(myProfile.getId());
    }
}
