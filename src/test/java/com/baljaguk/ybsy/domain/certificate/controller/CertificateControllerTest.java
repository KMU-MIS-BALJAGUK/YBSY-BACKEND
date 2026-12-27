package com.baljaguk.ybsy.domain.certificate.controller;

import static com.baljaguk.ybsy.domain.certificate.CertificateFixture.round;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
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
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Autowired private JdbcTemplate jdbc;

    private String auth;
    private Long me;
    private Long other;

    @BeforeEach
    void setUp() {
        String unique = UUID.randomUUID().toString();
        me = users.save(User.ofGoogle("cert-me-" + unique, "me-" + unique + "@example.com")).getId();
        other = users.save(User.ofGoogle("cert-other-" + unique, "other-" + unique + "@example.com")).getId();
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
    @DisplayName("공용 일정의 날짜와 상태·출처가 다른 공용 데이터와 무관하게 검색된다")
    void koreanHistory2027() throws Exception {
        String fixtureName = "한국사 검증-" + UUID.randomUUID();
        String[][] rounds = {
                {"82", "2027-01-12", "2027-01-19", "2027-02-13"},
                {"83", "2027-04-20", "2027-04-27", "2027-05-23"},
                {"84", "2027-07-06", "2027-07-13", "2027-08-07"},
                {"85", "2027-09-06", "2027-09-13", "2027-10-16"},
                {"86", "2027-11-02", "2027-11-09", "2027-11-27"}
        };
        for (String[] round : rounds) {
            jdbc.update("""
                    INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, prep_weeks,
                        default_study_hours, source_url, owner_id, schedule_status, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, 4, 5, ?, NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """, fixtureName, "제" + round[0] + "회", LocalDate.parse(round[1]), LocalDate.parse(round[2]),
                    LocalDate.parse(round[3]), "https://www.historyexam.go.kr/web/info/introduce/schedule");
        }
        for (String[] round : rounds) {
            String row = "$[?(@.round == '제" + round[0] + "회' && @.custom == false)]";
            mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", fixtureName))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath(row + ".applyStart", contains(round[1])))
                    .andExpect(jsonPath(row + ".applyEnd", contains(round[2])))
                    .andExpect(jsonPath(row + ".examDate", contains(round[3])))
                    .andExpect(jsonPath(row + ".scheduleStatus", contains("verified")))
                    .andExpect(jsonPath(row + ".sourceUrl", contains("https://www.historyexam.go.kr/web/info/introduce/schedule")));
        }
    }

    @Test
    @DisplayName("공식 시험 기간과 개인 시험일 미확인 상태를 함께 반환한다")
    void scheduleStatus() throws Exception {
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "정보처리기사"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.round == '2027년 정기 1회 필기')].scheduleStatus",
                        contains("unverified")))
                .andExpect(jsonPath("$[?(@.round == '2026년 정기 3회 필기')].scheduleStatus",
                        contains("unverified")));
    }

    @Test
    @DisplayName("갱신된 2027년 회차와 기존 회차의 시험 기간을 반환한다")
    void unverifiedAndEstimatedDates() throws Exception {
        String estimated = "$[?(@.round == '2027년 정기 1회 필기')]";
        String unverified = "$[?(@.round == '2026년 정기 3회 필기')]";
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "정보처리기사"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(estimated + ".scheduleStatus", contains("unverified")))
                .andExpect(jsonPath(estimated + ".applyStart", contains("2027-01-18")))
                .andExpect(jsonPath(estimated + ".applyEnd", contains("2027-01-21")))
                .andExpect(jsonPath(estimated + ".examDate", contains("2027-02-12")))
                .andExpect(jsonPath(estimated + ".examEndDate", contains("2027-03-02")))
                .andExpect(jsonPath(unverified + ".scheduleStatus", contains("unverified")))
                .andExpect(jsonPath(unverified + ".applyStart", contains("2026-07-20")))
                .andExpect(jsonPath(unverified + ".applyEnd", contains("2026-07-23")))
                .andExpect(jsonPath(unverified + ".examDate", contains("2026-08-07")))
                .andExpect(jsonPath(unverified + ".examEndDate", contains("2026-09-01")));
    }

    @Test
    @DisplayName("중복 공용 회차 중 예정명이 우선돼도 정식명과 기존 ID를 반환하고 개인 회차명은 유지한다")
    void legacyPublicRoundUsesOfficialDisplayName() throws Exception {
        Long legacyId = jdbc.queryForObject("SELECT id FROM certificates WHERE owner_id IS NULL AND name=? AND round=?",
                Long.class, "정보처리기사", "2027년 정기 1회 필기");
        jdbc.update("UPDATE certificates SET round=?, schedule_status='VERIFIED' WHERE id=?",
                "2027년 정기 1회 필기 (예정)", legacyId);
        var canonical = certificates.saveAndFlush(Certificate.of("정보처리기사", "2027년 정기 1회 필기",
                LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 12),
                6, BigDecimal.valueOf(8), null, null));
        var personal = certificates.saveAndFlush(Certificate.of("정보처리기사", "2027년 정기 1회 필기 (예정)",
                LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 12),
                6, BigDecimal.valueOf(8), null, me));

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "정보처리기사"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + legacyId + ")].round", contains("2027년 정기 1회 필기")))
                .andExpect(jsonPath("$[?(@.id == " + canonical.getId() + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.id == " + personal.getId() + ")].round", contains("2027년 정기 1회 필기 (예정)")));
    }

    @Test
    @DisplayName("공식 확인된 회차는 소문자 상태와 확인된 시험일을 반환한다")
    void verifiedDates() throws Exception {
        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", "한국사능력검정시험 심화"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scheduleStatus").value("verified"))
                .andExpect(jsonPath("$[0].examDate").value("2026-10-17"));
    }

    @Test
    @DisplayName("Swagger에서 소문자 상태와 미확인 일정 표시 지침을 안내한다")
    void swaggerDocumentsScheduleStatus() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/certificates'].get.description",
                        containsString("registrationVerified")))
                .andExpect(jsonPath("$.components.schemas.CertificateResponse.properties.scheduleStatus.enum",
                        hasItems("verified", "unverified", "estimated")));
    }

    @Test
    @DisplayName("미확인 회차도 저장된 접수 마감일을 반환한다")
    void unverifiedDeadline() throws Exception {
        String name = "마감-" + UUID.randomUUID();
        certificates.save(round(name, "1회", LocalDate.of(2000, 3, 22), null));

        mvc.perform(get("/certificates").header(HttpHeaders.AUTHORIZATION, auth).param("q", name))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].scheduleStatus").value("unverified"))
                .andExpect(jsonPath("$[0].applyEnd").value("2000-03-15"));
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
