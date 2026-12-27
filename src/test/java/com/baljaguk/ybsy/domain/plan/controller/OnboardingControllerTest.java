package com.baljaguk.ybsy.domain.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.certificate.repository.UserCertificateRepository;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OnboardingControllerTest.FixedClock.class)
class OnboardingControllerTest {
    @TestConfiguration
    static class FixedClock {
        @Bean @Primary Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-24T15:00:00Z"), ZoneOffset.UTC);
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtTokenProvider tokens;
    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired SemesterService semesters;
    @Autowired PlanRepository plans;
    @Autowired CertificateRepository certificates;
    @Autowired UserCertificateRepository selections;
    Long userId;
    Long semesterId;
    Long otherUserId;
    String authorization;
    final List<Long> publicCertificateIds = new ArrayList<>();
    final String plan = """
            {"title":"온보딩 계획","type":"activity","startWeek":1,"endWeek":4,
             "hoursPerWeek":3,"priority":"normal"}
            """;

    @BeforeEach
    void createUser() {
        String suffix = UUID.randomUUID().toString();
        User user = users.save(User.ofGoogle("onboarding-" + suffix, suffix + "@example.com"));
        userId = user.getId();
        semesterId = semesters.createFirstSemester(userId);
        Profile profile = Profile.createFor(user);
        profile.changeCurrentSemester(semesterId);
        profiles.saveAndFlush(profile);
        authorization = "Bearer " + tokens.issue(userId).value();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM user_certificates WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM plans WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM certificates WHERE owner_id = ?", userId);
        for (Long id : publicCertificateIds) jdbc.update("DELETE FROM certificates WHERE id = ?", id);
        jdbc.update("DELETE FROM profiles WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM semesters WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
        if (otherUserId != null) {
            jdbc.update("DELETE FROM certificates WHERE owner_id = ?", otherUserId);
            jdbc.update("DELETE FROM users WHERE id = ?", otherUserId);
        }
    }

    void send(String json, int statusCode) throws Exception {
        mvc.perform(post("/onboarding/plans").header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().is(statusCode));
    }

    @Test @DisplayName("인증하지 않으면 온보딩 일괄 저장을 거절한다")
    void requiresAuthentication() throws Exception {
        mvc.perform(post("/onboarding/plans").contentType(MediaType.APPLICATION_JSON)
                .content("{\"plans\":[],\"certificates\":[]}")).andExpect(status().isUnauthorized());
    }

    @Test @DisplayName("계획과 직접 입력 자격증을 현재 학기에 함께 저장한다")
    void savesPlanAndCustomCertificate() throws Exception {
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"name\":\"시험\",\"examDate\":\"2027-05-01\",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isEqualTo(1);
        assertThat(certificates.countByOwnerId(userId)).isEqualTo(1);
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).hasSize(1);
    }

    @Test @DisplayName("온보딩 요청에서 공용 자격증 30개를 저장할 수 있다")
    void acceptsThirtyCertificates() throws Exception {
        List<String> entries = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            var certificate = certificates.saveAndFlush(Certificate.of("한도 테스트 " + UUID.randomUUID(), "1회",
                    LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 1),
                    4, BigDecimal.valueOf(6), null, null));
            publicCertificateIds.add(certificate.getId());
            entries.add("{\"certificateId\":" + certificate.getId() + ",\"prepWeeks\":4,\"studyHours\":6}");
        }

        send("{\"plans\":[],\"certificates\":[" + String.join(",", entries) + "]}", 204);
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).hasSize(30);
    }

    @Test @DisplayName("자격증 31개 요청은 입력 오류를 반환하고 계획과 자격증을 저장하지 않는다")
    void rejectsMoreThanThirtyCertificatesBeforeSaving() throws Exception {
        String entry = "{\"certificateId\":1,\"prepWeeks\":4,\"studyHours\":6}";
        String body = "{\"plans\":[" + plan + "],\"certificates\":[" + String.join(",", java.util.Collections.nCopies(31, entry)) + "]}";

        mvc.perform(post("/onboarding/plans").header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("certificates"));
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
        assertThat(certificates.countByOwnerId(userId)).isZero();
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).isEmpty();
    }

    @Test @DisplayName("온보딩 직접 입력은 한국 날짜로 접수를 시작하고 시험 전날 마감하며 자동 날짜로 기록한다")
    void savesInferredRegistrationDatesInKorea() throws Exception {
        send("{\"plans\":[],\"certificates\":[{\"name\":\"날짜 확인\",\"examDate\":\"2027-05-01\",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        var certificate = certificates.findFirstByOwnerIdAndNameAndExamDateOrderByIdAsc(userId, "날짜 확인", LocalDate.of(2027, 5, 1)).orElseThrow();
        assertThat(certificate.getApplyStart()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(certificate.getApplyEnd()).isEqualTo(LocalDate.of(2027, 4, 30));
        assertThat(certificate.getApplyStartInferred()).isTrue();
        assertThat(certificate.getApplyEndInferred()).isTrue();
        mvc.perform(get("/me/certificates").header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].certificate.applyStartInferred").value(true))
                .andExpect(jsonPath("$[0].certificate.applyEndInferred").value(true));
        mvc.perform(get("/certificates").header("Authorization", authorization).param("q", "날짜 확인"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].applyStartInferred").value(true))
                .andExpect(jsonPath("$[0].applyEndInferred").value(true));
    }

    @Test @DisplayName("존재하지 않는 회차로 실패하면 앞서 저장한 계획도 취소한다")
    void rollsBackOnCertificateFailure() throws Exception {
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"certificateId\":999999999,\"prepWeeks\":4,\"studyHours\":6}]}", 404);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
        assertThat(certificates.countByOwnerId(userId)).isZero();
    }

    @Test @DisplayName("접수가 마감된 본인 직접 추가 회차도 온보딩에서 선택한다")
    void acceptsClosedCustomCertificate() throws Exception {
        var exam = LocalDate.of(2027, 1, 10);
        var certificate = certificates.saveAndFlush(Certificate.of("마감된 시험", "온보딩 테스트", exam.minusDays(20),
                exam.minusDays(17), exam, 4, BigDecimal.TEN, null, userId));
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"certificateId\":" + certificate.getId()
                + ",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isEqualTo(1);
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).hasSize(1);
    }

    private Long closedPublicCertificate(boolean verified) {
        var exam = LocalDate.of(2027, 1, 10);
        var cert = certificates.saveAndFlush(Certificate.of("공용 테스트 " + UUID.randomUUID(), "1회",
                exam.minusDays(20), exam.minusDays(17), exam, 4, BigDecimal.TEN, null, null));
        publicCertificateIds.add(cert.getId());
        if (verified) jdbc.update("UPDATE certificates SET registration_verified = TRUE WHERE id = ?", cert.getId());
        return cert.getId();
    }

    @Test @DisplayName("공식 접수가 마감된 공용 회차는 거절하고 계획 저장을 되돌린다")
    void rejectsClosedVerifiedPublicCertificate() throws Exception {
        Long id = closedPublicCertificate(true);
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"certificateId\":" + id
                + ",\"prepWeeks\":4,\"studyHours\":6}]}", 409);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).isEmpty();
    }

    @Test @DisplayName("이미 선택한 공용 회차도 공식 접수가 마감되면 갱신하지 않는다")
    void rejectsUpdatingClosedVerifiedPublicCertificate() throws Exception {
        Long id = closedPublicCertificate(true);
        jdbc.update("INSERT INTO user_certificates (user_id, semester_id, certificate_id, prep_weeks, study_hours, created_at, updated_at) VALUES (?, ?, ?, 4, 6, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", userId, semesterId, id);
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"certificateId\":" + id
                + ",\"prepWeeks\":8,\"studyHours\":9}]}", 409);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
        assertThat(selections.findByUserIdAndSemesterIdAndCertificateId(userId, semesterId, id).orElseThrow().getPrepWeeks()).isEqualTo(4);
    }

    @Test @DisplayName("접수 기간이 미확인인 공용 회차는 날짜만으로 마감 처리하지 않는다")
    void acceptsUnverifiedPublicRegistration() throws Exception {
        Long id = closedPublicCertificate(false);
        send("{\"plans\":[],\"certificates\":[{\"certificateId\":" + id
                + ",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        assertThat(selections.findByUserIdAndSemesterIdAndCertificateId(userId, semesterId, id)).isPresent();
    }

    @Test @DisplayName("같은 직접 입력 자격증을 재사용하고 현재 학기 학습 시간을 갱신한다")
    void reusesAndUpdatesCustomSelection() throws Exception {
        String first = "{\"plans\":[],\"certificates\":[{\"name\":\"재사용\",\"examDate\":\"2027-05-01\",\"prepWeeks\":4,\"studyHours\":6}]}";
        String second = "{\"plans\":[],\"certificates\":[{\"name\":\"재사용\",\"examDate\":\"2027-05-01\",\"prepWeeks\":8,\"studyHours\":9}]}";
        send(first, 204);
        send(second, 204);
        assertThat(certificates.countByOwnerId(userId)).isEqualTo(1);
        var saved = selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId);
        assertThat(saved).hasSize(1);
        assertThat(saved.getFirst().getPrepWeeks()).isEqualTo(8);
        assertThat(saved.getFirst().getStudyHours()).isEqualByComparingTo("9");
        assertThat(saved.getFirst().getCertificate().getApplyStart()).isEqualTo(LocalDate.of(2026, 12, 25));
    }

    @Test @DisplayName("기존 직접 추가 회차를 온보딩에서 재사용해도 입력한 접수 기간은 유지한다")
    void preservesExistingCustomRegistrationDates() throws Exception {
        var exam = LocalDate.of(2027, 5, 1);
        var certificate = certificates.saveAndFlush(Certificate.of("기존 회차", "1회", LocalDate.of(2027, 1, 3),
                LocalDate.of(2027, 2, 3), exam, 4, BigDecimal.TEN, null, userId));
        send("{\"plans\":[],\"certificates\":[{\"name\":\"기존 회차\",\"examDate\":\"2027-05-01\",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        var saved = certificates.findById(certificate.getId()).orElseThrow();
        assertThat(saved.getApplyStart()).isEqualTo(LocalDate.of(2027, 1, 3));
        assertThat(saved.getApplyEnd()).isEqualTo(LocalDate.of(2027, 2, 3));
        assertThat(certificates.countByOwnerId(userId)).isEqualTo(1);
    }

    @Test @DisplayName("다른 사용자 소유 자격증으로 실패하면 계획도 저장하지 않는다")
    void rejectsOtherUsersCertificate() throws Exception {
        Long other = users.save(User.ofGoogle("other-" + UUID.randomUUID(), UUID.randomUUID() + "@example.com")).getId();
        otherUserId = other;
        var exam = LocalDate.of(2027, 5, 1);
        Certificate certificate = certificates.saveAndFlush(Certificate.of("남의 시험", "1회", exam.minusDays(3), exam.minusDays(1), exam, 4, BigDecimal.TEN, null, other));
        send("{\"plans\":[" + plan + "],\"certificates\":[{\"certificateId\":" + certificate.getId() + ",\"prepWeeks\":4,\"studyHours\":6}]}", 404);
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
    }

    @Test @DisplayName("온보딩의 주차와 날짜를 함께 받은 계획은 개강일 기준으로 주차를 계산한다")
    void acceptsDatesAlongsideWeeks() throws Exception {
        jdbc.update("UPDATE semesters SET semester_start = ? WHERE id = ?", LocalDate.of(2027, 3, 1), semesterId);
        String both = "{\"title\":\"날짜 계획\",\"type\":\"activity\",\"startWeek\":1,\"endWeek\":2,"
                + "\"startDate\":\"2027-03-08\",\"endDate\":\"2027-03-14\",\"hoursPerWeek\":3,\"priority\":\"normal\"}";
        send("{\"plans\":[" + both + "],\"certificates\":[]}", 204);
        var saved = plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId);
        assertThat(saved).hasSize(1);
        assertThat(saved.getFirst().getPeriod().startWeek()).isEqualTo(2);
    }

    @Test @DisplayName("뒤의 회차가 유효하지 않으면 앞서 생성한 직접 자격증도 취소한다")
    void rollsBackCustomCertificateOnLaterFailure() throws Exception {
        String first = "{\"name\":\"시험\",\"examDate\":\"2027-05-01\",\"prepWeeks\":4,\"studyHours\":6}";
        String invalid = "{\"certificateId\":999999999,\"prepWeeks\":4,\"studyHours\":6}";
        send("{\"plans\":[],\"certificates\":[" + first + "," + invalid + "]}", 404);
        assertThat(certificates.countByOwnerId(userId)).isZero();
        assertThat(selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)).isEmpty();
    }

    @Test @DisplayName("한국 날짜 기준 오늘과 지난 시험일은 거절하고 계획도 저장하지 않는다")
    void rejectsTodayAndPastAndRollsBack() throws Exception {
        for (String date : new String[]{"2026-12-24", "2026-12-25"}) {
            String body = "{\"plans\":[" + plan + "],\"certificates\":[{\"name\":\"시험\",\"examDate\":\"" + date
                    + "\",\"prepWeeks\":4,\"studyHours\":6}]}";
            send(body, 400);
            assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
            assertThat(certificates.countByOwnerId(userId)).isZero();
        }
    }

    @Test @DisplayName("한국 날짜 기준 내일 시험은 직접 입력할 수 있다")
    void acceptsTomorrowInKorea() throws Exception {
        send("{\"plans\":[],\"certificates\":[{\"name\":\"내일 시험\",\"examDate\":\"2026-12-26\",\"prepWeeks\":4,\"studyHours\":6}]}", 204);
        assertThat(certificates.countByOwnerId(userId)).isEqualTo(1);
        var certificate = certificates.findFirstByOwnerIdAndNameAndExamDateOrderByIdAsc(userId, "내일 시험", LocalDate.of(2026, 12, 26)).orElseThrow();
        assertThat(certificate.getApplyStart()).isEqualTo(LocalDate.of(2026, 12, 25));
        assertThat(certificate.getApplyEnd()).isEqualTo(LocalDate.of(2026, 12, 25));
    }

    @Test @DisplayName("정수가 아닌 회차 ID와 주수는 JSON 요청 단계에서 거절한다")
    void rejectsNonIntegerFields() throws Exception {
        for (String field : new String[]{"\"certificateId\":1.5,\"prepWeeks\":4", "\"certificateId\":1,\"prepWeeks\":4.5", "\"certificateId\":\"1\",\"prepWeeks\":4"}) {
            mvc.perform(post("/onboarding/plans").header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"plans\":[],\"certificates\":[{" + field + ",\"studyHours\":8}]}"))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
    }
}
