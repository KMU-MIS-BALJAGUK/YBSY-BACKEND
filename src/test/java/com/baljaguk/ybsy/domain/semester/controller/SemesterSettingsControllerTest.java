package com.baljaguk.ybsy.domain.semester.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.service.UserService;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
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

/** 지금 학기 설정 수정 (PUT /semesters/current). 규칙은 원본 화면 schemas.ts semesterSchema 와 같다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SemesterSettingsControllerTest {

    /** 정상 요청. 테스트마다 한 칸씩 바꿔서 쓴다. */
    private static final String VALID = """
            {"semesterStart":"2026-09-01","midtermWeek":8,"finalWeek":15,"studyStyle":"cram",
             "monHours":6,"tueHours":6,"wedHours":6,"thuHours":6,"friHours":6,"satHours":10,"sunHours":10}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserService userService;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @DisplayName("학기 설정을 저장하면 200 과 바뀐 지금 학기가 오고, DB 에도 저장된다")
    void saveSettings() throws Exception {
        // given: 가입 직후 (설정 중인 첫 학기)
        User me = signUp("sub-1", "me@gmail.com");

        // when & then
        putSettings(me, VALID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(currentSemesterOf(me)))
                .andExpect(jsonPath("$.current").value(true))
                .andExpect(jsonPath("$.semesterStart").value("2026-09-01"))
                .andExpect(jsonPath("$.studyStyle").value("cram"))
                .andExpect(jsonPath("$.satHours").value(10));

        flushAndClear();
        Semester saved = semesterRepository.findById(currentSemesterOf(me)).orElseThrow();
        assertThat(saved.getSemesterStart()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(saved.getStudyStyle()).isEqualTo(StudyStyle.CRAM);
        assertThat(saved.getMidtermWeek()).isEqualTo(8);
        assertThat(saved.getFinalWeek()).isEqualTo(15);
        assertThat(saved.getMonHours()).isEqualTo(6);
        assertThat(saved.getSunHours()).isEqualTo(10);
    }

    @Test
    @DisplayName("지금 학기만 바뀌고 다른 학기와 다른 사용자의 학기는 그대로다")
    void changesOnlyCurrentSemester() throws Exception {
        // given
        User me = signUp("sub-1", "me@gmail.com");
        User other = signUp("sub-2", "other@gmail.com");
        Long anotherOfMine = semesterRepository.save(Semester.empty(me.getId())).getId();

        // when
        putSettings(me, VALID).andExpect(status().isOk());

        // then
        flushAndClear();
        assertThat(semesterRepository.findById(anotherOfMine).orElseThrow().hasStartDate()).isFalse();
        assertThat(semesterRepository.findById(currentSemesterOf(other)).orElseThrow().hasStartDate()).isFalse();
    }

    @Test
    @DisplayName("설정을 마친 학기는 떠나도 빈 학기로 보지 않아 지우지 않는다")
    void configuredSemesterIsKeptOnSwitch() throws Exception {
        // given: 지금 학기를 설정하고, 다른 학기를 하나 더 만든다
        User me = signUp("sub-1", "me@gmail.com");
        Long configured = currentSemesterOf(me);
        putSettings(me, VALID).andExpect(status().isOk());
        Long next = semesterRepository.save(Semester.empty(me.getId())).getId();

        // when
        call(post("/semesters/{id}/switch", next), me).andExpect(status().isNoContent());

        // then
        flushAndClear();
        assertThat(semesterRepository.findById(configured)).isPresent();
    }

    @Test
    @DisplayName("기말고사가 중간고사보다 앞이거나 같으면 400")
    void rejectFinalBeforeMidterm() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        putSettings(me, VALID.replace("\"finalWeek\":15", "\"finalWeek\":8"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("finalWeekAfterMidterm"));
    }

    @Test
    @DisplayName("시험 주차가 16주를 넘으면 400")
    void rejectWeekOver16() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        putSettings(me, VALID.replace("\"finalWeek\":15", "\"finalWeek\":17"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("finalWeek"));
    }

    @Test
    @DisplayName("하루 시간이 24를 넘으면 400")
    void rejectDayOver24() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        putSettings(me, VALID.replace("\"monHours\":6", "\"monHours\":25"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("monHours"));
    }

    @Test
    @DisplayName("한 주 합계가 0시간이면 400")
    void rejectZeroWeeklyHours() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");
        String allZero = VALID.replaceAll("Hours\":\\d+", "Hours\":0");

        putSettings(me, allZero)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("weeklyHoursPositive"));
    }

    @Test
    @DisplayName("개강일이 없으면 400 이고 학기는 바뀌지 않는다")
    void rejectMissingStart() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        putSettings(me, VALID.replace("\"semesterStart\":\"2026-09-01\",", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("semesterStart"));

        flushAndClear();
        assertThat(semesterRepository.findById(currentSemesterOf(me)).orElseThrow().hasStartDate()).isFalse();
    }

    @Test
    @DisplayName("모르는 공부 성향이면 400")
    void rejectUnknownStudyStyle() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        putSettings(me, VALID.replace("\"cram\"", "\"somewhat_cram\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("토큰 없이 부르면 401")
    void rejectWithoutToken() throws Exception {
        mockMvc.perform(put("/semesters/current").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isUnauthorized());
    }

    // ── 도우미 ───────────────────────────────────────────

    /** 실제 가입 처리: 사용자 + 프로필 + 첫 학기(설정 중) + 지금 학기 지정 (#16). */
    private User signUp(String sub, String email) {
        return userService.findOrCreateGoogleUser(sub, email, null);
    }

    private Long currentSemesterOf(User user) {
        return profileRepository.findByUserId(user.getId()).orElseThrow().getCurrentSemesterId();
    }

    private ResultActions putSettings(User as, String json) throws Exception {
        return call(put("/semesters/current").contentType(MediaType.APPLICATION_JSON).content(json), as);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, User as) throws Exception {
        String token = jwtTokenProvider.issue(as.getId()).value();
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
