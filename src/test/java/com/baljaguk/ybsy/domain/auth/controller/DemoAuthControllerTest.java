package com.baljaguk.ybsy.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * local 프로필에서 데모 로그인이 동작하는지.
 * 프로필 순서 {"local", "test"}: 뒤에 오는 test 설정이 이겨서, local 의 MySQL 대신 test 의 H2 를 쓴다.
 * local 은 데모 빈(@Profile("local"))을 켜는 용도로만 쓴다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
@Transactional
class DemoAuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("처음 보는 데모 이메일이면 계정을 만들고 Google 로그인과 같은 토큰·쿠키를 준다")
    void createsDemoAccount() throws Exception {
        // when
        MvcResult result = demoLogin("""
                {"email":"demo1@hakgi.test","displayName":"김예보"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        // then: 데모 계정 + 프로필 이름
        User user = userRepository.findByEmail("demo1@hakgi.test").orElseThrow();
        assertThat(user.isDemo()).isTrue();
        assertThat(user.getGoogleSub()).isNull();
        assertThat(profileRepository.findByUserId(user.getId()).orElseThrow().getDisplayName()).isEqualTo("김예보");
        assertThat(profileRepository.findByUserId(user.getId()).orElseThrow().getCurrentSemesterId()).isNotNull();
        assertThat(semesterRepository.existsByUserId(user.getId())).isTrue();

        // then: 토큰은 이 사용자 것이고 Refresh 쿠키도 온다
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        assertThat(jwtTokenProvider.parseUserId(accessToken)).isEqualTo(user.getId());
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).startsWith("refresh_token=").contains("HttpOnly");
    }

    @Test
    @DisplayName("같은 데모 이메일로 다시 로그인하면 같은 계정이고, 이름은 바뀌지 않는다")
    void reusesDemoAccount() throws Exception {
        demoLogin("""
                {"email":"demo1@hakgi.test","displayName":"김예보"}""").andExpect(status().isOk());

        demoLogin("""
                {"email":"demo1@hakgi.test","displayName":"다른이름"}""").andExpect(status().isOk());

        assertThat(userRepository.count()).isEqualTo(1);
        assertThat(semesterRepository.count()).isEqualTo(1);
        User user = userRepository.findByEmail("demo1@hakgi.test").orElseThrow();
        assertThat(profileRepository.findByUserId(user.getId()).orElseThrow().getDisplayName()).isEqualTo("김예보");
    }

    @Test
    @DisplayName("@hakgi.test 가 아닌 이메일은 400 이고 계정을 만들지 않는다")
    void rejectsNonDemoEmail() throws Exception {
        demoLogin("""
                {"email":"someone@gmail.com"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"));

        // 비슷하게 생긴 도메인도 막는다
        demoLogin("""
                {"email":"x@hakgi.test.evil.com"}""").andExpect(status().isBadRequest());

        assertThat(userRepository.count()).isZero();
    }

    private ResultActions demoLogin(String json) throws Exception {
        return mockMvc.perform(post("/auth/demo").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
