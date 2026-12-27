package com.baljaguk.ybsy.domain.certificate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(UserCertificateControllerTest.FixedClock.class)
@Transactional
class UserCertificateControllerTest {
    @TestConfiguration
    static class FixedClock {
        @Bean @Primary Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-24T15:30:00Z"), ZoneOffset.UTC);
        }
    }
    @Autowired MockMvc mvc;
    @Autowired JwtTokenProvider tokens;
    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired SemesterRepository semesters;
    @Autowired SemesterService semesterService;
    @Autowired CertificateRepository certificates;
    @Autowired EntityManager em;
    Long userId;
    Long semesterId;
    String auth;

    @BeforeEach void setUp() {
        User user = users.save(User.ofGoogle("selection-user", "selection@example.com"));
        userId = user.getId();
        semesterId = semesterService.createFirstSemester(userId);
        profiles.save(Profile.createFor(user)).changeCurrentSemester(semesterId);
        auth = "Bearer " + tokens.issue(userId).value();
    }
    Long round(LocalDate deadline, Long owner, boolean verified) {
        Certificate c = certificates.saveAndFlush(Certificate.of("테스트", deadline.toString(), deadline.minusDays(5), deadline,
                deadline.plusDays(10), 4, new BigDecimal("7.5"), null, owner));
        Long id = c.getId();
        if (verified) {
            em.createNativeQuery("UPDATE certificates SET schedule_status = 'VERIFIED', registration_verified = true WHERE id = :id")
                    .setParameter("id", id).executeUpdate();
            em.clear();
        }
        return id;
    }
    org.springframework.test.web.servlet.ResultActions select(Long id) throws Exception {
        return mvc.perform(post("/me/certificates").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"certificateId\":" + id + "}"));
    }
    @Test @DisplayName("인증 없이 선택 목록을 조회하면 401을 반환한다")
    void unauthorized() throws Exception {
        mvc.perform(get("/me/certificates")).andExpect(status().isUnauthorized());
    }
    @Test @DisplayName("접수가 마감된 본인 직접 추가 회차도 선택할 수 있다")
    void acceptsOwnCertificateAfterRegistration() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 24), userId, false);
        select(id).andExpect(status().isCreated()).andExpect(jsonPath("$.certificateId").value(id));
        mvc.perform(get("/me/certificates").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].certificate.id").value(id));
    }
    @Test @DisplayName("회차를 선택하고 기본값을 조회·수정·해제한다")
    void createUpdateDelete() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 25), null, true);
        select(id).andExpect(status().isCreated()).andExpect(jsonPath("$.prepWeeks").value(4))
                .andExpect(jsonPath("$.studyHours").value(7.5));
        select(id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CERTIFICATE_ALREADY_SELECTED"));
        mvc.perform(get("/me/certificates").header("Authorization", auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].certificate.id").value(id));
        mvc.perform(patch("/me/certificates/{id}", id).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"prepWeeks\":16,\"studyHours\":40}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.prepWeeks").value(16));
        mvc.perform(delete("/me/certificates/{id}", id).header("Authorization", auth)).andExpect(status().isNoContent());
        em.flush();
        assertThat(certificates.existsById(id)).isTrue();
        mvc.perform(get("/me/certificates").header("Authorization", auth)).andExpect(jsonPath("$").isEmpty());
    }
    @Test @DisplayName("예정명을 선택한 학기에는 정식명으로 같은 공용 회차를 다시 선택할 수 없다")
    void equivalentRoundCannotBeSelectedTwice() throws Exception {
        em.createNativeQuery("UPDATE certificates SET round='2027년 정기 1회 필기 (예정)' WHERE owner_id IS NULL AND name='정보처리기사' AND round='2027년 정기 1회 필기'").executeUpdate();
        em.clear();
        var legacy = certificates.searchVisible(userId, "정보처리기사").stream()
                .filter(c -> c.getRound().equals("2027년 정기 1회 필기 (예정)"))
                .findFirst().orElseThrow();
        var canonical = certificates.saveAndFlush(Certificate.of("정보처리기사", "2027년 정기 1회 필기",
                LocalDate.of(2027, 1, 18), LocalDate.of(2027, 1, 21), LocalDate.of(2027, 2, 12),
                6, BigDecimal.valueOf(8), null, null));
        em.createNativeQuery("INSERT INTO user_certificates (user_id, semester_id, certificate_id, study_hours, prep_weeks, created_at, updated_at) VALUES (:u, :s, :c, 8, 6, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)")
                .setParameter("u", userId).setParameter("s", semesterId).setParameter("c", legacy.getId()).executeUpdate();
        select(canonical.getId()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CERTIFICATE_ALREADY_SELECTED"));
        mvc.perform(get("/me/certificates").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].certificateId").value(legacy.getId()))
                .andExpect(jsonPath("$[0].certificate.round").value("2027년 정기 1회 필기"));
    }

    @Test @DisplayName("공식 확인된 회차를 선택하고 소수 둘째 자리 학습 시간을 저장한다")
    void verifiedRoundAndPrecision() throws Exception {
        Long id = round(LocalDate.of(2027, 1, 19), null, true);
        select(id).andExpect(status().isCreated());
        mvc.perform(patch("/me/certificates/{id}", id).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"studyHours\":1.25}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyHours").value(1.25));
        em.flush();
        em.clear();
        mvc.perform(get("/me/certificates").header("Authorization", auth))
                .andExpect(jsonPath("$[0].studyHours").value(1.25));
    }
    @Test @DisplayName("확인된 접수 마감일이 지났으면 개인 시험일이 미확인이어도 선택하지 않는다")
    void confirmedDeadlineHasPassed() throws Exception {
        Long expired = round(LocalDate.of(2026, 12, 24), null, true);
        em.createNativeQuery("UPDATE certificates SET schedule_status='UNVERIFIED' WHERE id=:id").setParameter("id", expired).executeUpdate();
        em.clear();
        select(expired).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CERTIFICATE_REGISTRATION_CLOSED"));
    }
    @Test @DisplayName("나중에 등록된 공식 확인 공용 회차도 접수 확인으로 표시하고 마감 후 선택을 막는다")
    void verifiedPublicRoundWithDefaultFlag() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 24), null, false);
        em.createNativeQuery("UPDATE certificates SET schedule_status='VERIFIED' WHERE id=:id")
                .setParameter("id", id).executeUpdate();
        em.clear();
        mvc.perform(get("/certificates").header("Authorization", auth).param("q", "테스트"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].registrationVerified", org.hamcrest.Matchers.contains(true)));
        select(id).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CERTIFICATE_REGISTRATION_CLOSED"));
    }
    @Test @DisplayName("나중에 공식 일정 불일치가 확인되면 저장된 별도 확인값이 없는 공용 회차는 미확인이다")
    void demotedPublicRoundWithDefaultFlag() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 24), null, false);
        em.createNativeQuery("UPDATE certificates SET schedule_status='VERIFIED' WHERE id=:id")
                .setParameter("id", id).executeUpdate();
        em.createNativeQuery("UPDATE certificates SET schedule_status='UNVERIFIED' WHERE id=:id")
                .setParameter("id", id).executeUpdate();
        em.clear();
        select(id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificate.registrationVerified").value(false));
    }

    @Test @DisplayName("시험일이 미확인인 회차도 선택하고 미확인 상태를 반환한다")
    void canChooseUnverifiedRound() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 31), null, false);
        select(id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificate.scheduleStatus").value("unverified"))
                .andExpect(jsonPath("$.certificate.registrationVerified").value(false));
    }
    @Test @DisplayName("공식 확인되지 않은 접수 마감일로 선택을 거절하지 않는다")
    void unknownDeadlineDoesNotBlock() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 24), null, false);
        select(id).andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificate.registrationVerified").value(false));
    }
    @Test @DisplayName("공식 접수 기간이 확인된 정보처리 시험 기간을 미확인 시험일로 선택한다")
    void canChooseOfficialWindow() throws Exception {
        var cert = certificates.searchVisible(userId, "정보처리기사").stream()
                .filter(c -> c.getRound().equals("2027년 정기 1회 필기"))
                .findFirst().orElseThrow();
        select(cert.getId()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.certificate.scheduleStatus").value("unverified"))
                .andExpect(jsonPath("$.certificate.registrationVerified").value(true));
    }
    @Test @DisplayName("다른 사용자의 회차는 선택하지 못한다")
    void otherOwner() throws Exception {
        Long other = users.save(User.ofGoogle("selection-other", "other-selection@example.com")).getId();
        Long id = round(LocalDate.of(2026, 12, 31), other, false);
        select(id).andExpect(status().isNotFound());
    }
    @Test @DisplayName("다른 사용자의 선택은 수정하거나 해제할 수 없다")
    void otherSelectionCannotBeChanged() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 25), null, true);
        select(id).andExpect(status().isCreated());
        User other = users.save(User.ofGoogle("selection-other", "other-selection@example.com"));
        Long otherSemester = semesterService.createFirstSemester(other.getId());
        profiles.save(Profile.createFor(other)).changeCurrentSemester(otherSemester);
        String otherAuth = "Bearer " + tokens.issue(other.getId()).value();
        mvc.perform(patch("/me/certificates/{id}", id).header("Authorization", otherAuth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"prepWeeks\":2}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/me/certificates/{id}", id).header("Authorization", otherAuth))
                .andExpect(status().isNotFound());
        mvc.perform(get("/me/certificates").header("Authorization", auth))
                .andExpect(jsonPath("$[0].certificateId").value(id));
    }
    @Test @DisplayName("개강일이 없어도 선택한 회차가 있으면 학기 전환 시 학기를 보존한다")
    void switchKeepsSelections() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 25), null, true);
        select(id).andExpect(status().isCreated());
        Long next = semesters.saveAndFlush(Semester.empty(userId)).getId();
        semesterService.switchSemester(userId, next);
        em.flush();
        assertThat(semesters.existsById(semesterId)).isTrue();
        mvc.perform(get("/me/certificates").header("Authorization", auth)).andExpect(jsonPath("$").isEmpty());
        mvc.perform(patch("/me/certificates/{id}", id).header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"prepWeeks\":2}"))
                .andExpect(status().isNotFound());
    }
    @Test @DisplayName("준비 기간과 학습 시간 범위를 벗어나면 수정하지 않는다")
    void invalidUpdate() throws Exception {
        Long id = round(LocalDate.of(2026, 12, 25), null, true);
        select(id).andExpect(status().isCreated());
        for (String body : new String[]{"{}", "{\"prepWeeks\":17}", "{\"studyHours\":0.5}", "{\"studyHours\":1.234}", "{\"prepWeeks\":1.9}", "{\"prepWeeks\":\"3\"}"}) {
            mvc.perform(patch("/me/certificates/{id}", id).header("Authorization", auth)
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
    }
}
