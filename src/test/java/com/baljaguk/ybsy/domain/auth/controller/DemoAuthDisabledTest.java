package com.baljaguk.ybsy.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.auth.service.DemoAuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * local·dev 가 아닐 때(운영과 같은 조건) 데모 로그인이 아예 없는지.
 * 비밀번호 없이 로그인되는 기능이라 운영에 켜지면 안 된다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoAuthDisabledTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ApplicationContext context;

    @Test
    @DisplayName("local·dev 프로필이 아니면 데모 로그인 빈이 없고 POST /auth/demo 는 404")
    void demoLoginIsAbsent() throws Exception {
        assertThat(context.getBeanNamesForType(DemoAuthService.class)).isEmpty();
        assertThat(context.getBeanNamesForType(DemoAuthController.class)).isEmpty();

        mockMvc.perform(post("/auth/demo").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email":"demo1@hakgi.test"}"""))
                .andExpect(status().isNotFound());
    }
}
