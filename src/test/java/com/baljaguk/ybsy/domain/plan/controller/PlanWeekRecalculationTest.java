package com.baljaguk.ybsy.domain.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.plan.service.PlanWeekRecalculationService;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlanWeekRecalculationTest {
    @Autowired MockMvc mvc;
    @MockitoSpyBean PlanWeekRecalculationService recalculateService;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired SemesterService semesters;
    @Autowired PlanRepository plans;
    @Autowired JwtTokenProvider tokens;
    Long userId;
    Long semesterId;
    Long otherId;
    Long otherSemesterId;
    String auth;
    String otherAuth;

    @BeforeEach void setup() {
        User user = user(); userId = user.getId();
        semesterId = semesters.createFirstSemester(userId);
        Profile profile = Profile.createFor(user); profile.changeCurrentSemester(semesterId); profiles.saveAndFlush(profile);
        auth = "Bearer " + tokens.issue(userId).value();
        User other = user(); otherId = other.getId();
        otherSemesterId = semesters.createFirstSemester(otherId);
        Profile otherProfile = Profile.createFor(other); otherProfile.changeCurrentSemester(otherSemesterId); profiles.saveAndFlush(otherProfile);
        otherAuth = "Bearer " + tokens.issue(otherId).value();
        jdbc.update("UPDATE semesters SET semester_start = ? WHERE id IN (?, ?)", LocalDate.of(2027, 3, 1), semesterId, otherSemesterId);
    }

    private User user() {
        String suffix = UUID.randomUUID().toString();
        return users.save(User.ofGoogle("week-recalculation-" + suffix, suffix + "@example.com"));
    }

    @AfterEach void cleanup() {
        for (Long id : new Long[]{userId, otherId}) {
            jdbc.update("DELETE FROM plans WHERE user_id = ?", id);
            jdbc.update("DELETE FROM profiles WHERE user_id = ?", id);
            jdbc.update("DELETE FROM semesters WHERE user_id = ?", id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        }
    }

    private void datedPlan(String bearer, String title, String start, String end) throws Exception {
        String body = "{\"title\":\"" + title + "\",\"type\":\"activity\",\"startDate\":\"" + start
                + "\",\"endDate\":\"" + end + "\",\"hoursPerWeek\":3,\"priority\":\"normal\"}";
        mvc.perform(post("/plans").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
    }

    private String settings(String start) {
        return "{\"semesterStart\":\"" + start + "\",\"midtermWeek\":8,\"finalWeek\":15,\"studyStyle\":\"steady\","
                + "\"monHours\":1,\"tueHours\":0,\"wedHours\":0,\"thuHours\":0,\"friHours\":0,\"satHours\":0,\"sunHours\":0}";
    }

    private Plan plan(String title, Long owner, Long semester) {
        return plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(owner, semester).stream()
                .filter(p -> p.getTitle().equals(title)).findFirst().orElseThrow();
    }

    @Test @DisplayName("개강일 변경 시 겹치는 날짜 계획만 주차를 조정하고 학기 밖 건수와 다른 사용자 데이터를 보존한다")
    void recalculatesCurrentSemesterOnly() throws Exception {
        datedPlan(auth, "이동", "2027-03-15", "2027-03-28");
        datedPlan(auth, "부분", "2027-03-03", "2027-03-10");
        datedPlan(auth, "범위 밖", "2027-03-01", "2027-03-07");
        datedPlan(otherAuth, "남의 계획", "2027-03-15", "2027-03-28");
        mvc.perform(post("/plans").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"주차 계획\",\"type\":\"activity\",\"startWeek\":2,\"endWeek\":3,\"hoursPerWeek\":3,\"priority\":\"normal\"}"))
                .andExpect(status().isCreated());
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(settings("2027-03-08")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.semesterStart").value("2027-03-08"))
                .andExpect(jsonPath("$.recalculatedPlanCount").value(2)).andExpect(jsonPath("$.outsidePlanCount").value(1));
        assertThat(plan("이동", userId, semesterId).getPeriod().startWeek()).isEqualTo(2);
        assertThat(plan("이동", userId, semesterId).getPeriod().endWeek()).isEqualTo(3);
        assertThat(plan("부분", userId, semesterId).getPeriod().startWeek()).isEqualTo(1);
        assertThat(plan("부분", userId, semesterId).getPeriod().endWeek()).isEqualTo(1);
        assertThat(plan("부분", userId, semesterId).getPeriod().startDate()).isEqualTo(LocalDate.of(2027, 3, 3));
        assertThat(plan("범위 밖", userId, semesterId).getPeriod().startWeek()).isEqualTo(1);
        assertThat(plan("주차 계획", userId, semesterId).getPeriod().startWeek()).isEqualTo(2);
        assertThat(plan("남의 계획", otherId, otherSemesterId).getPeriod().startWeek()).isEqualTo(3);
    }

    @Test @DisplayName("개강일이 같으면 계획을 다시 계산하지 않는다")
    void unchangedStart() throws Exception {
        datedPlan(auth, "변경 없음", "2027-03-15", "2027-03-28");
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(settings("2027-03-01")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recalculatedPlanCount").value(0)).andExpect(jsonPath("$.outsidePlanCount").value(0));
        assertThat(plan("변경 없음", userId, semesterId).getPeriod().startWeek()).isEqualTo(3);
    }

    @Test @DisplayName("새 학기의 끝에 걸친 계획은 16주차까지만 반영한다")
    void clipsAtEnd() throws Exception {
        datedPlan(auth, "학기 끝", "2027-06-13", "2027-06-20");
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(settings("2027-02-22")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recalculatedPlanCount").value(1));
        assertThat(plan("학기 끝", userId, semesterId).getPeriod().endWeek()).isEqualTo(16);
    }

    @Test @DisplayName("재계산 도중 실패하면 개강일과 앞서 바뀐 계획 주차가 함께 취소된다")
    void rollsBackSettingsAndPlansOnFailure() throws Exception {
        datedPlan(auth, "롤백", "2027-03-15", "2027-03-28");
        PlanWeekRecalculationService target = AopTestUtils.getTargetObject(recalculateService);
        Mockito.doAnswer(invocation -> { invocation.callRealMethod(); throw new IllegalStateException("재계산 실패"); })
                .when(target).recalculate(Mockito.eq(userId), Mockito.eq(semesterId), Mockito.eq(LocalDate.of(2027, 3, 8)));
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(settings("2027-03-08")))
                .andExpect(status().isInternalServerError());
        assertThat(jdbc.queryForObject("SELECT semester_start FROM semesters WHERE id = ?", LocalDate.class, semesterId))
                .isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(plan("롤백", userId, semesterId).getPeriod().startWeek()).isEqualTo(3);
    }

    @Test @DisplayName("로그인하지 않으면 학기 설정을 수정할 수 없다")
    void requiresAuthentication() throws Exception {
        mvc.perform(put("/semesters/current").contentType(MediaType.APPLICATION_JSON).content(settings("2027-03-08")))
                .andExpect(status().isUnauthorized());
    }
}
