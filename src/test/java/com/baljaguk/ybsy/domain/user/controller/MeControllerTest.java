package com.baljaguk.ybsy.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.domain.user.service.UserService;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MeControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private EntityManager entityManager;
    @Autowired private UserService userService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private Clock clock;

    // ── GET /me ──────────────────────────────────────────

    @Test
    @DisplayName("내 정보를 조회하면 토큰 주인의 프로필이 나온다")
    void getMe() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        call(get("/me"), me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(me.getId()))
                .andExpect(jsonPath("$.email").value("me@gmail.com"))
                .andExpect(jsonPath("$.displayName").doesNotExist())
                .andExpect(jsonPath("$.privacyAgreedAt").doesNotExist())
                .andExpect(jsonPath("$.demo").value(false));
    }

    @Test
    @DisplayName("토큰 없이 /me 를 부르면 401")
    void getMeWithoutToken() throws Exception {
        mockMvc.perform(get("/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("탈퇴해서 없는 사용자의 토큰으로 부르면 404")
    void getMeAfterDeleted() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        String token = jwtTokenProvider.issue(me.getId()).value();
        call(delete("/me"), me).andExpect(status().isNoContent());

        mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("동의와 학기 설정을 모두 마쳐야 onboardingCompleted 가 true 다")
    void onboardingCompleted() throws Exception {
        // given: 가입 직후 (학기는 있지만 설정 전)
        User me = userService.findOrCreateGoogleUser("sub-1", "me@gmail.com", "박승수");
        call(get("/me"), me).andExpect(jsonPath("$.onboardingCompleted").value(false));

        // when: 학기 설정만 저장 → 아직 false
        saveSemesterSettings(me);
        call(get("/me"), me).andExpect(jsonPath("$.onboardingCompleted").value(false));

        // then: 동의까지 하면 true (PATCH 응답에서 바로 보인다)
        patchMe(me, """
                {"privacyAgreed":true}""").andExpect(jsonPath("$.onboardingCompleted").value(true));
        call(get("/me"), me).andExpect(jsonPath("$.onboardingCompleted").value(true));
    }

    @Test
    @DisplayName("동의만 하고 학기 설정을 안 했으면 onboardingCompleted 는 false 다. 남이 설정을 마쳐도 영향이 없다")
    void onboardingNeedsMySemester() throws Exception {
        User me = userService.findOrCreateGoogleUser("sub-1", "me@gmail.com", "박승수");
        User other = userService.findOrCreateGoogleUser("sub-2", "other@gmail.com", "다른 사람");
        saveSemesterSettings(other);

        patchMe(me, """
                {"privacyAgreed":true}""").andExpect(jsonPath("$.onboardingCompleted").value(false));
    }

    // ── PATCH /me ────────────────────────────────────────

    @Test
    @DisplayName("이름을 바꾸면 앞뒤 공백을 지워 저장하고, 보내지 않은 칸은 그대로다")
    void updateDisplayName() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        call(patch("/me").contentType(MediaType.APPLICATION_JSON).content("""
                {"displayName":"  승수  "}"""), me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("승수"))
                .andExpect(jsonPath("$.privacyAgreedAt").doesNotExist());
    }

    @Test
    @DisplayName("이름에 빈 문자열을 보내면 이름이 지워진다")
    void clearDisplayName() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        patchMe(me, """
                {"displayName":"승수"}""").andExpect(status().isOk());

        patchMe(me, """
                {"displayName":""}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").doesNotExist());
    }

    @Test
    @DisplayName("이름이 40자를 넘으면 400")
    void displayNameTooLong() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        patchMe(me, "{\"displayName\":\"" + "가".repeat(41) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("displayName"));
    }

    @Test
    @DisplayName("동의하면 서버 시각이 기록되고, 다시 동의해도 처음 시각이 유지된다")
    void agreePrivacyOnce() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        // 서버와 같은 Clock 으로 잰다. Instant.now() 는 0.1µs 까지 재지만 서버 Clock 은 µs 로 자르므로,
        // 둘이 같은 순간을 읽으면 기록된 시각이 before 보다 작아져 가끔 실패했다 (예: .976202 < .9762027).
        Instant before = clock.instant();

        patchMe(me, """
                {"privacyAgreed":true}""").andExpect(status().isOk());
        Instant first = profileOf(me).getPrivacyAgreedAt();

        patchMe(me, """
                {"privacyAgreed":true}""").andExpect(status().isOk());

        assertThat(first).isAfterOrEqualTo(before);
        assertThat(profileOf(me).getPrivacyAgreedAt()).isEqualTo(first);
    }

    @Test
    @DisplayName("동의를 false 로 보내 철회하려 하면 400")
    void cannotWithdrawPrivacy() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        patchMe(me, """
                {"privacyAgreed":false}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("privacyAgreed"));
    }

    @Test
    @DisplayName("내 정보를 바꿔도 다른 사용자의 프로필은 그대로다")
    void updateDoesNotTouchOthers() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        User other = signUp("sub-2", "other@gmail.com");

        patchMe(me, """
                {"displayName":"승수","privacyAgreed":true}""").andExpect(status().isOk());

        Profile othersProfile = profileOf(other);
        assertThat(othersProfile.getDisplayName()).isNull();
        assertThat(othersProfile.getPrivacyAgreedAt()).isNull();
    }

    // ── DELETE /me ───────────────────────────────────────

    @Test
    @DisplayName("탈퇴하면 204, 사용자·프로필·Refresh 토큰이 모두 지워지고 쿠키 삭제 응답이 온다")
    void deleteMe() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        String refresh = refreshTokenService.issue(me).value();
        flushAndClear();

        call(delete("/me"), me)
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        flushAndClear();

        assertThat(userRepository.findById(me.getId())).isEmpty();
        assertThat(profileRepository.findByUserId(me.getId())).isEmpty(); // ON DELETE CASCADE
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(refresh))).isEmpty();
    }

    @Test
    @DisplayName("실제 가입 경로로 만든 사용자가 탈퇴하면 학기까지 지워진다 (users → profiles·semesters CASCADE)")
    void deleteRemovesSemesters() throws Exception {
        // given: 가입 처리(UserService)로 만들어 첫 학기·현재 학기 지정까지 된 사용자
        User me = userService.findOrCreateGoogleUser("sub-1", "me@gmail.com", "박승수");
        Long semesterId = profileOf(me).getCurrentSemesterId();
        assertThat(semesterId).isNotNull();
        flushAndClear();

        // when
        call(delete("/me"), me).andExpect(status().isNoContent());
        flushAndClear();

        // then: profiles.current_semester_id → semesters 를 서로 가리켜도 같이 지워진다
        assertThat(userRepository.findById(me.getId())).isEmpty();
        assertThat(profileRepository.findByUserId(me.getId())).isEmpty();
        assertThat(semesterRepository.findById(semesterId)).isEmpty();
    }

    @Test
    @DisplayName("탈퇴해도 다른 사용자의 데이터는 그대로다")
    void deleteDoesNotTouchOthers() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        User other = signUp("sub-2", "other@gmail.com");
        flushAndClear();

        call(delete("/me"), me).andExpect(status().isNoContent());
        flushAndClear();

        assertThat(userRepository.findById(other.getId())).isPresent();
        assertThat(profileRepository.findByUserId(other.getId())).isPresent();
    }

    @Test
    @DisplayName("데모 계정은 탈퇴할 수 없다 (403)")
    void demoCannotDelete() throws Exception {
        User demo = userRepository.save(User.ofDemo("demo1@hakgi.test"));
        profileRepository.save(Profile.createFor(demo));

        call(delete("/me"), demo)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("USER_DEMO_ACCOUNT_CANNOT_DELETE"));

        assertThat(userRepository.findById(demo.getId())).isPresent();
    }

    // ── 도우미 ───────────────────────────────────────────

    private User signUp(String sub, String email) {
        User user = userRepository.save(User.ofGoogle(sub, email));
        profileRepository.save(Profile.createFor(user));
        return user;
    }

    private ResultActions call(MockHttpServletRequestBuilder request, User as) throws Exception {
        String token = jwtTokenProvider.issue(as.getId()).value();
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private ResultActions patchMe(User as, String json) throws Exception {
        return call(patch("/me").contentType(MediaType.APPLICATION_JSON).content(json), as);
    }

    private void saveSemesterSettings(User as) throws Exception {
        call(put("/semesters/current").contentType(MediaType.APPLICATION_JSON).content("""
                {"semesterStart":"2026-09-01","midtermWeek":8,"finalWeek":15,"studyStyle":"steady",
                 "monHours":6,"tueHours":6,"wedHours":6,"thuHours":6,"friHours":6,"satHours":10,"sunHours":10}"""), as)
                .andExpect(status().isOk());
    }

    private Profile profileOf(User user) {
        return profileRepository.findByUserId(user.getId()).orElseThrow();
    }

    /**
     * 지금까지의 변경을 DB 에 보내고(flush) JPA 가 기억하던 객체를 비운다(clear).
     * 탈퇴는 DB 의 ON DELETE CASCADE 로 지워지는데, JPA 는 그걸 모르고 지워진 프로필을 계속 기억하고 있을 수 있다.
     * 비워 두면 다음 조회가 실제 DB 에서 읽어 온다.
     */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
