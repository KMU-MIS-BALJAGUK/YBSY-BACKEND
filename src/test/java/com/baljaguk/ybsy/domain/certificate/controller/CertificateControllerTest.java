package com.baljaguk.ybsy.domain.certificate.controller;

import static com.baljaguk.ybsy.domain.certificate.CertificateFixture.round;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CertificateControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private UserRepository users;
    @Autowired private CertificateRepository certificates;

    private String auth;
    private Long me;
    private Long other;

    @BeforeEach
    void setUp() {
        me = users.save(User.ofGoogle("cert-me", "me@example.com")).getId();
        other = users.save(User.ofGoogle("cert-other", "other@example.com")).getId();
        auth = "Bearer " + tokens.issue(me).value();
    }

    @Test
    @DisplayName("로그인하지 않으면 공용 목록도 조회할 수 없다")
    void unauthorized() throws Exception {
        mvc.perform(get("/certificates")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("현재 학기가 없어도 공용 회차와 내 회차만 조회하고 소유자 ID는 노출하지 않는다")
    void list() throws Exception {
        LocalDate exam = LocalDate.of(2026, 3, 22);
        var shared = certificates.save(Certificate.of("공용-" + UUID.randomUUID(), "1회",
                exam.minusDays(14), exam.minusDays(7), exam, 6, new BigDecimal("8.5"),
                "https://example.org/exam", null));
        var mine = certificates.save(round("나", "2회", exam, me));
        var hidden = certificates.save(round("다", "3회", exam, other));
        String publicRow = "$[?(@.id == " + shared.getId() + ")]";
        String myRow = "$[?(@.id == " + mine.getId() + ")]";

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + hidden.getId() + ")]").isEmpty())
                .andExpect(jsonPath(publicRow + ".name", contains(shared.getName())))
                .andExpect(jsonPath(publicRow + ".round", contains("1회")))
                .andExpect(jsonPath(publicRow + ".prepWeeks", contains(6)))
                .andExpect(jsonPath(publicRow + ".defaultStudyHours", contains(8.5)))
                .andExpect(jsonPath(publicRow + ".sourceUrl", contains("https://example.org/exam")))
                .andExpect(jsonPath(publicRow + ".custom", contains(false)))
                .andExpect(jsonPath(myRow + ".name", contains("나")))
                .andExpect(jsonPath(myRow + ".custom", contains(true)))
                .andExpect(jsonPath("$[*].ownerId").doesNotHaveJsonPath());
    }

    @Test
    @DisplayName("예상 회차와 미확인 회차는 API에서 확정 일정과 구분된다")
    void scheduleStatus() throws Exception {
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "정보처리기사"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.round == '2027년 정기 1회 필기 (예정)')].scheduleStatus",
                        contains("ESTIMATED")))
                .andExpect(jsonPath("$[?(@.round == '2026년 정기 3회 필기')].scheduleStatus",
                        contains("UNVERIFIED")));
    }

    @Test
    @DisplayName("예상 일정의 모든 날짜는 응답에서 숨기고 확인된 일정은 반환한다")
    void verifiedAndEstimatedDates() throws Exception {
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "정보처리기사"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.scheduleStatus == 'ESTIMATED')].examDate", contains((Object) null)))
                .andExpect(jsonPath("$[?(@.scheduleStatus == 'ESTIMATED')].applyStart", contains((Object) null)))
                .andExpect(jsonPath("$[?(@.scheduleStatus == 'ESTIMATED')].applyEnd", contains((Object) null)));
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "한국사능력검정시험 심화"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scheduleStatus").value("VERIFIED"))
                .andExpect(jsonPath("$[0].examDate").value("2026-10-17"));
    }

    @Test
    @DisplayName("미확인 공용 회차의 날짜는 응답에서 숨긴다")
    void closedRound() throws Exception {
        String name = "마감-" + UUID.randomUUID();
        certificates.save(round(name, "1회", LocalDate.of(2000, 3, 22), null));

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", name))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].applyEnd").doesNotExist());
    }

    @Test
    @DisplayName("이름을 부분 검색할 때 다른 사용자 ID를 보내도 본인과 공용 범위만 검색한다")
    void search() throws Exception {
        LocalDate exam = LocalDate.of(2026, 4, 5);
        String keyword = UUID.randomUUID().toString();
        var mine = certificates.save(round("정보" + keyword + "기사", "1회", exam, me));
        certificates.save(round("정보" + keyword + "산업기사", "1회", exam, other));
        certificates.save(round("다른 시험-" + UUID.randomUUID(), "1회", exam, null));

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth)
                        .param("q", "  " + keyword + "  ").param("userId", other.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine.getId()));
    }

    @Test
    @DisplayName("다른 사람의 개인 회차만 검색어와 일치하면 빈 배열을 반환한다")
    void hidden() throws Exception {
        String name = "개인시험-" + UUID.randomUUID();
        certificates.save(round(name, "1회", LocalDate.of(2026, 4, 5), other));

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", name))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
