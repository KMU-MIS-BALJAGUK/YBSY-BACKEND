package com.baljaguk.ybsy.domain.certificate.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.entity.UserCertificate;
import com.baljaguk.ybsy.domain.certificate.repository.UserCertificateRepository;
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
@Import(CustomCertificateControllerTest.FixedClock.class)
@Transactional
class CustomCertificateControllerTest {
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
    @Autowired UserCertificateRepository selections;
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
            em.createNativeQuery("UPDATE certificates SET schedule_status = 'VERIFIED' WHERE id = :id")
                    .setParameter("id", id).executeUpdate();
            em.clear();
        }
        return id;
    }
    org.springframework.test.web.servlet.ResultActions select(Long id) throws Exception {
        return mvc.perform(post("/me/certificates").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content("{\"certificateId\":" + id + "}"));
    }
    @Test @DisplayName("직접 추가하면 기본 접수일과 미확인 상태로 저장하고 현재 학기에 선택한다")
    void createCustom() throws Exception {
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"  직접 시험  \",\"examDate\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.certificate.name").value("직접 시험"))
                .andExpect(jsonPath("$.certificate.round").value("직접 추가"))
                .andExpect(jsonPath("$.certificate.applyStart").value("2027-02-19"))
                .andExpect(jsonPath("$.certificate.applyEnd").value("2027-02-19"))
                .andExpect(jsonPath("$.certificate.scheduleStatus").value("unverified"))
                .andExpect(jsonPath("$.certificate.applyStartInferred").value(true))
                .andExpect(jsonPath("$.certificate.applyEndInferred").value(true))
                .andExpect(jsonPath("$.certificate.custom").value(true));
        mvc.perform(get("/me/certificates").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].certificate.name").value("직접 시험"));
    }
    @Test @DisplayName("직접 추가의 날짜가 유효하지 않거나 같은 이름과 회차면 저장하지 않는다")
    void invalidAndDuplicateCustom() throws Exception {
        String bad = "{\"name\":\"시험\",\"examDate\":\"2027-02-20\",\"applyStart\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6}";
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest());
        String ok = "{\"name\":\"시험\",\"examDate\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6}";
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(ok)).andExpect(status().isCreated());
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(ok))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CERTIFICATE_DUPLICATED"));
        assertThat(certificates.countByOwnerId(userId)).isEqualTo(1);
    }
    @Test @DisplayName("계정당 직접 추가 회차는 20개를 초과할 수 없다")
    void ownLimit() throws Exception {
        for (int i = 0; i < 20; i++) certificates.save(Certificate.of("제한", "회" + i, LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 2), LocalDate.of(2027, 2, 1), 4, BigDecimal.TEN, null, userId));
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"초과\",\"examDate\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CERTIFICATE_OWN_LIMIT_EXCEEDED"));
    }
    @Test @DisplayName("직접 추가 회차만 본인이 삭제할 수 있으며 선택도 함께 삭제된다")
    void deleteCustomOwnership() throws Exception {
        Long own = round(LocalDate.of(2026, 12, 31), userId, false);
        Long publicId = round(LocalDate.of(2026, 12, 30), null, false);
        Long otherId = users.save(User.ofGoogle("owner-other", "owner-other@example.com")).getId();
        Long other = round(LocalDate.of(2026, 12, 29), otherId, false);
        select(own).andExpect(status().isCreated());
        em.flush(); em.clear();
        for (Long id : new Long[]{publicId, other})
            mvc.perform(delete("/certificates/{id}", id).header("Authorization", auth)).andExpect(status().isNotFound());
        mvc.perform(delete("/certificates/{id}", own).header("Authorization", auth)).andExpect(status().isNoContent());
        em.flush(); em.clear();
        assertThat(certificates.existsById(own)).isFalse();
        mvc.perform(get("/me/certificates").header("Authorization", auth)).andExpect(jsonPath("$").isEmpty());
        assertThat(certificates.existsById(publicId)).isTrue();
        assertThat(certificates.existsById(other)).isTrue();
    }

    @Test @DisplayName("입력한 접수일과 자동 채운 접수일을 각각 구분해 보존한다")
    void customDateOrigins() throws Exception {
        String body = "{\"name\":\"출처 구분\",\"examDate\":\"2027-03-01\",\"applyEnd\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6,\"sourceUrl\":\"https://example.com/exam\"}";
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.certificate.applyStartInferred").value(true))
                .andExpect(jsonPath("$.certificate.applyEndInferred").value(false));
        em.flush(); em.clear();
        mvc.perform(get("/me/certificates").header("Authorization", auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].certificate.applyStartInferred").value(true))
                .andExpect(jsonPath("$[0].certificate.applyEndInferred").value(false));
    }
    @Test @DisplayName("주소 형식과 MySQL 날짜 범위가 올바르지 않으면 저장하지 않는다")
    void customInvalidUrlAndDate() throws Exception {
        for (String body : new String[]{
                "{\"name\":\"a\",\"examDate\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6,\"sourceUrl\":\"javascript:alert(1)\"}",
                "{\"name\":\"a\",\"examDate\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6,\"sourceUrl\":\"https://\"}",
                "{\"name\":\"a\",\"examDate\":\"1000-01-01\",\"prepWeeks\":4,\"studyHours\":6}",
                "{\"name\":\"a\",\"examDate\":\"+10000-01-01\",\"prepWeeks\":4,\"studyHours\":6}"}) {
            mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        assertThat(certificates.countByOwnerId(userId)).isZero();
    }
    @Test @DisplayName("직접 추가 회차 삭제 시 다른 학기의 선택도 함께 지워진다")
    void deleteCustomAcrossSemesters() throws Exception {
        Long own = round(LocalDate.of(2027, 2, 1), userId, false);
        select(own).andExpect(status().isCreated());
        Long otherSemester = semesters.saveAndFlush(Semester.empty(userId)).getId();
        selections.saveAndFlush(UserCertificate.create(userId, otherSemester, certificates.findById(own).orElseThrow(), 4, BigDecimal.TEN));
        em.flush(); em.clear();
        mvc.perform(delete("/certificates/{id}", own).header("Authorization", auth)).andExpect(status().isNoContent());
        em.flush(); em.clear();
        assertThat(selections.findByUserIdAndSemesterIdAndCertificateId(userId, semesterId, own)).isEmpty();
        assertThat(selections.findByUserIdAndSemesterIdAndCertificateId(userId, otherSemester, own)).isEmpty();
        assertThat(semesters.existsById(otherSemester)).isTrue();
    }

    @Test @DisplayName("모든 접수일을 입력하면 자동 채움 표시가 없고 기존 회차의 출처 미상은 유지한다")
    void givenDatesAndLegacyOrigins() throws Exception {
        Long legacy = round(LocalDate.of(2027, 2, 1), userId, false);
        em.flush(); em.clear();
        mvc.perform(get("/certificates").header("Authorization", auth).param("q", "테스트"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(legacy))
                .andExpect(jsonPath("$[0].applyStartInferred").isEmpty())
                .andExpect(jsonPath("$[0].applyEndInferred").isEmpty());
        String body = "{\"name\":\"입력일\",\"examDate\":\"2027-03-01\",\"applyStart\":\"2027-02-01\",\"applyEnd\":\"2027-02-20\",\"prepWeeks\":4,\"studyHours\":6}";
        mvc.perform(post("/certificates/custom").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.certificate.applyStartInferred").value(false))
                .andExpect(jsonPath("$.certificate.applyEndInferred").value(false));
    }

}
