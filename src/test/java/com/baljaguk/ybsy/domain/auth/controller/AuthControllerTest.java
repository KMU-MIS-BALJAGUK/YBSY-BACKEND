package com.baljaguk.ybsy.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.auth.google.GoogleIdTokenVerifier;
import com.baljaguk.ybsy.domain.auth.google.GoogleTokenClient;
import com.baljaguk.ybsy.domain.auth.google.GoogleUser;
import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/**
 * POST /auth/google 을 실제 요청처럼 보내 본다. Google 쪽 두 부분(코드 교환, id_token 검증)만 가짜로 바꾸고
 * 나머지(가입, DB 저장, JWT 발급, 쿠키)는 진짜로 돈다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional // 테스트가 끝나면 DB 변경을 되돌려 테스트끼리 데이터를 공유하지 않는다
class AuthControllerTest {

    private static final String REDIRECT_URI = "http://localhost:5173/auth/callback";
    private static final String VERIFIER = "v".repeat(43);

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean private GoogleTokenClient googleTokenClient;
    @MockitoBean private GoogleIdTokenVerifier googleIdTokenVerifier;

    @Test
    @DisplayName("처음 로그인하면 사용자와 프로필(Google 이름)이 만들어지고 Access 토큰과 Refresh 쿠키를 받는다")
    void firstLoginSignsUp() throws Exception {
        // given
        googleReturns("google-sub-1", "me@gmail.com", "박승수");

        // when
        MvcResult result = login("auth-code", VERIFIER, REDIRECT_URI)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.accessTokenExpiresAt").isNotEmpty())
                .andReturn();

        // then: 가입
        User user = userRepository.findByGoogleSub("google-sub-1").orElseThrow();
        assertThat(user.getEmail()).isEqualTo("me@gmail.com");
        Profile profile = profileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(profile.getDisplayName()).isEqualTo("박승수");

        // then: 첫 학기가 만들어지고 현재 학기로 지정된다 (원본 create_first_semester)
        assertThat(semesterRepository.findAll()).hasSize(1);
        Semester first = semesterRepository.findAll().getFirst();
        assertThat(first.getUserId()).isEqualTo(user.getId());
        assertThat(profile.getCurrentSemesterId()).isEqualTo(first.getId());

        // then: Access 토큰 안의 사용자 id
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        assertThat(jwtTokenProvider.parseUserId(accessToken)).isEqualTo(user.getId());

        // then: 쿠키 속성
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie)
                .startsWith("refresh_token=")
                .contains("HttpOnly", "Secure", "Path=/auth", "SameSite=Lax", "Max-Age=");

        // then: DB 에는 원문이 아니라 해시만 있다
        String raw = cookieValue(setCookie);
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(raw))).isPresent();
        assertThat(refreshTokenRepository.findByTokenHash(raw)).isEmpty();
    }

    @Test
    @DisplayName("이미 가입한 사람이 다시 로그인하면 새로 가입되지 않고, 바뀐 이메일은 반영된다")
    void returningUser() throws Exception {
        // given
        googleReturns("google-sub-1", "old@gmail.com");
        login("code-1", VERIFIER, REDIRECT_URI).andExpect(status().isOk());
        Long userId = userRepository.findByGoogleSub("google-sub-1").orElseThrow().getId();

        // when
        googleReturns("google-sub-1", "new@gmail.com");
        login("code-2", VERIFIER, REDIRECT_URI).andExpect(status().isOk());

        // then
        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(semesterRepository.count()).isEqualTo(1); // 다시 로그인해도 학기가 또 생기지 않는다
        assertThat(userRepository.findById(userId).orElseThrow().getEmail()).isEqualTo("new@gmail.com");
    }

    @Test
    @DisplayName("다시 로그인할 때는 Google 이름으로 덮어쓰지 않는다 (사용자가 바꾼 이름 유지)")
    void returningUserKeepsDisplayName() throws Exception {
        // given: 가입 후 사용자가 이름을 바꿨다
        googleReturns("google-sub-1", "me@gmail.com", "박승수");
        login("code-1", VERIFIER, REDIRECT_URI).andExpect(status().isOk());
        Long userId = userRepository.findByGoogleSub("google-sub-1").orElseThrow().getId();
        profileRepository.findByUserId(userId).orElseThrow().changeDisplayName("승수");

        // when: Google 이름은 그대로인 채 다시 로그인
        googleReturns("google-sub-1", "me@gmail.com", "박승수");
        login("code-2", VERIFIER, REDIRECT_URI).andExpect(status().isOk());

        // then
        assertThat(profileRepository.findByUserId(userId).orElseThrow().getDisplayName()).isEqualTo("승수");
    }

    @Test
    @DisplayName("Google 이름이 40자를 넘으면 앞 40자만 저장하고 로그인은 성공한다")
    void longGoogleNameIsCut() throws Exception {
        googleReturns("google-sub-1", "me@gmail.com", "가".repeat(45));

        login("auth-code", VERIFIER, REDIRECT_URI).andExpect(status().isOk());

        Long userId = userRepository.findByGoogleSub("google-sub-1").orElseThrow().getId();
        assertThat(profileRepository.findByUserId(userId).orElseThrow().getDisplayName()).isEqualTo("가".repeat(40));
    }

    @Test
    @DisplayName("허용 목록에 없는 redirectUri 는 Google 을 부르기 전에 400 으로 막는다")
    void redirectUriNotAllowed() throws Exception {
        login("auth-code", VERIFIER, "https://evil.example.com/callback")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_REDIRECT_URI_NOT_ALLOWED"));

        verifyNoInteractions(googleTokenClient);
    }

    @Test
    @DisplayName("Google 이 코드를 거절하면 401 AUTH_GOOGLE_FAILED")
    void googleRejectsCode() throws Exception {
        given(googleTokenClient.exchangeCode(any(), any(), any()))
                .willThrow(new BusinessException(ErrorCode.AUTH_GOOGLE_FAILED));

        login("used-code", VERIFIER, REDIRECT_URI)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_GOOGLE_FAILED"));
    }

    @Test
    @DisplayName("다른 Google 계정이 이미 쓰는 이메일로는 가입할 수 없다 (409)")
    void emailAlreadyUsed() throws Exception {
        // given
        googleReturns("google-sub-1", "me@gmail.com");
        login("code-1", VERIFIER, REDIRECT_URI).andExpect(status().isOk());

        // when & then
        googleReturns("google-sub-2", "me@gmail.com");
        login("code-2", VERIFIER, REDIRECT_URI)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH_EMAIL_ALREADY_USED"));
    }

    @Test
    @DisplayName("필수 값이 비어 있으면 400 과 어떤 칸이 틀렸는지 알려 준다")
    void blankFields() throws Exception {
        login("", "short", REDIRECT_URI)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'codeVerifier')]").exists());

        verifyNoInteractions(googleTokenClient);
    }

    private void googleReturns(String sub, String email) {
        googleReturns(sub, email, null);
    }

    private void googleReturns(String sub, String email, String name) {
        given(googleTokenClient.exchangeCode(any(), any(), any())).willReturn("fake-id-token");
        given(googleIdTokenVerifier.verify("fake-id-token")).willReturn(new GoogleUser(sub, email, name));
    }

    private org.springframework.test.web.servlet.ResultActions login(String code, String verifier, String redirectUri)
            throws Exception {
        String body = """
                {"code":"%s","codeVerifier":"%s","redirectUri":"%s"}""".formatted(code, verifier, redirectUri);
        return mockMvc.perform(post("/auth/google").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String cookieValue(String setCookie) {
        Matcher m = Pattern.compile("^refresh_token=([^;]+)").matcher(setCookie);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
