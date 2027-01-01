package com.baljaguk.ybsy.domain.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PlanControllerTest {
    private static final String BODY = """
            {"title":"수학","type":"class","credits":3,"startWeek":1,"endWeek":16,
             "hoursPerWeek":3.5,"priority":"high","studyDays":[6,0],"examOnly":"final"}
            """;

    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private UserRepository users;
    @Autowired private ProfileRepository profiles;
    @Autowired private SemesterRepository semesters;
    @Autowired private SemesterService semesterService;
    @Autowired private PlanRepository plans;
    @Autowired private EntityManager em;
    private Long userId;
    private Long semesterId;
    private String auth;

    @BeforeEach
    void setUp() {
        User user = users.save(User.ofGoogle("plan-user", "plan@example.com"));
        userId = user.getId();
        semesterId = semesterService.createFirstSemester(userId);
        profiles.save(Profile.createFor(user)).changeCurrentSemester(semesterId);
        auth = "Bearer " + tokens.issue(userId).value();
    }

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post("/plans").header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    @DisplayName("인증 없이 계획을 요청하면 401을 반환한다")
    void unauthorized() throws Exception {
        mvc.perform(get("/plans")).andExpect(status().isUnauthorized());
        mvc.perform(post("/plans").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("수업을 등록하면 로그인 사용자와 현재 학기가 자동 지정되고 요일과 시험 방식이 유지된다")
    void createClass() throws Exception {
        create(BODY).andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        em.flush();
        em.clear();
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isOne();
        mvc.perform(get("/plans").header("Authorization", auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("수학"))
                .andExpect(jsonPath("$[0].studyDays[0]").value(0))
                .andExpect(jsonPath("$[0].studyDays[1]").value(6))
                .andExpect(jsonPath("$[0].examOnly").value("final"));
    }

    @Test
    @DisplayName("계획 생성과 수정 응답의 시각은 저장된 시각과 일치한다")
    void responseContainsPersistedTimestamps() throws Exception {
        create(BODY).andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        em.flush();
        Long id = plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId).getFirst().getId();
        Instant previousUpdatedAt = Instant.parse("2000-01-01T00:00:00Z");
        em.createNativeQuery("UPDATE plans SET updated_at = :updatedAt WHERE id = :id")
                .setParameter("updatedAt", previousUpdatedAt).setParameter("id", id).executeUpdate();
        em.clear();
        var result = mvc.perform(patch("/plans/{id}", id).header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"수정한 수학\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("수정한 수학"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty()).andReturn();
        em.clear();
        var saved = plans.findById(id).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("수정한 수학");
        Instant stored = saved.getUpdatedAt();
        assertThat(stored).isAfter(previousUpdatedAt);
        String response = result.getResponse().getContentAsString();
        Instant returned = Instant.parse(JsonPath.read(response, "$.updatedAt"));
        // DATETIME(6)은 마이크로초 단위로 저장하지만 응답에는 나노초가 남을 수 있다.
        assertThat(Duration.between(stored, returned).abs()).isLessThan(Duration.ofNanos(1_000));
    }

    @Test
    @DisplayName("개강일로부터 7일씩 주차를 계산하고 원래 날짜도 반환한다")
    void dates() throws Exception {
        em.flush();
        em.createNativeQuery("UPDATE semesters SET semester_start = '2026-03-02' WHERE id = :id")
                .setParameter("id", semesterId).executeUpdate();
        em.clear();
        create("""
                {"title":"발표","type":"project","startDate":"2026-03-08","endDate":"2026-03-09",
                 "hoursPerWeek":0.5,"priority":"normal"}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.startWeek").value(1))
                .andExpect(jsonPath("$.endWeek").value(2)).andExpect(jsonPath("$.endDate").value("2026-03-09"));
    }

    @Test
    @DisplayName("계획이 있는 미설정 학기를 떠나도 데이터가 보존되고 새 학기에는 이전 계획이 보이지 않는다")
    void switchWithPlans() throws Exception {
        create(BODY).andExpect(status().isCreated());
        Long next = semesters.save(Semester.empty(userId)).getId();
        semesterService.switchSemester(userId, next);
        em.flush();
        em.clear();
        assertThat(plans.existsByUserIdAndSemesterId(userId, semesterId)).isTrue();
        mvc.perform(get("/plans").header("Authorization", auth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        create(BODY).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("프로필이 타인 학기를 가리키면 조회와 등록 모두 404를 반환한다")
    void foreignSemester() throws Exception {
        User other = users.save(User.ofGoogle("other", "other@example.com"));
        profiles.findByUserId(userId).orElseThrow().changeCurrentSemester(semesterService.createFirstSemester(other.getId()));
        mvc.perform(get("/plans").header("Authorization", auth)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
        create(BODY).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("앞뒤 공백을 제외하고 같은 제목은 학기 안에서 중복 등록할 수 없다")
    void duplicate() throws Exception {
        create(BODY).andExpect(status().isCreated());
        create(BODY.replace("수학", " 수학 ")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_TITLE_DUPLICATED"));
    }

    @Test
    @DisplayName("30번째 계획까지 등록되고 31번째는 충돌 오류를 반환한다")
    void limit() throws Exception {
        for (int i = 1; i <= 30; i++) {
            create(BODY.replace("수학", "수학" + i)).andExpect(status().isCreated());
        }
        create(BODY).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_LIMIT_EXCEEDED"));
    }

    @Test
    @DisplayName("시작 주차가 종료 주차보다 늦으면 기간 오류를 반환한다")
    void reversed() throws Exception {
        create(BODY.replace(":1,", ":5,").replace(":16,", ":2,")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
    }

    @Test
    @DisplayName("수업 외 유형에 학점과 시험 옵션을 보내면 거절한다")
    void classOption() throws Exception {
        create(BODY.replace("class", "activity")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PLAN_INVALID_CLASS_OPTION"));
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "1234567890123456789012345678901"})
    @DisplayName("공백 제목과 30자를 넘는 제목은 거절한다")
    void invalidTitle(String title) throws Exception {
        create(BODY.replace("수학", title)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.25", "60.5"})
    @DisplayName("시간 범위와 0.5 단위를 검증한다")
    void invalidHours(String hours) throws Exception {
        create(BODY.replace("3.5", hours)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("시험 없는 12학점 수업은 주당 60시간까지 등록할 수 있다")
    void noExam() throws Exception {
        create("""
                {"title":"실습","type":"class","credits":12,"noExam":true,
                 "hoursPerWeek":60,"priority":"low","startWeek":16,"endWeek":16}
                """).andExpect(status().isCreated()).andExpect(jsonPath("$.noExam").value(true));
    }

    @Test
    @DisplayName("소문자 유형과 custom 부담 수준, 월요일과 일요일을 저장하고 그대로 반환한다")
    void frontendContract() throws Exception {
        String body = BODY.replace("\"hoursPerWeek\":3.5", "\"loadLevel\":\"custom\",\"hoursPerWeek\":3.5");
        create(body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("class"))
                .andExpect(jsonPath("$.priority").value("high"))
                .andExpect(jsonPath("$.loadLevel").value("custom"))
                .andExpect(jsonPath("$.examOnly").value("final"))
                .andExpect(jsonPath("$.studyDays[0]").value(0))
                .andExpect(jsonPath("$.studyDays[1]").value(6));
        em.flush();
        em.clear();
        mvc.perform(get("/plans").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].loadLevel").value("custom"))
                .andExpect(jsonPath("$[0].studyDays[0]").value(0))
                .andExpect(jsonPath("$[0].studyDays[1]").value(6));
    }

    @Test
    @DisplayName("부담 수준을 생략하면 normal로 저장한다")
    void defaultLoad() throws Exception {
        create(BODY).andExpect(status().isCreated()).andExpect(jsonPath("$.loadLevel").value("normal"));
        em.flush();
        em.clear();
        mvc.perform(get("/plans").header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].loadLevel").value("normal"));
    }

    @Test
    @DisplayName("부담 수준에 null을 보내면 normal을 사용한다")
    void nullLoad() throws Exception {
        create(BODY.replace("{", "{\"loadLevel\":null,"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.loadLevel").value("normal"));
    }

    @Test
    @DisplayName("요일 7과 알 수 없는 부담 수준은 거절한다")
    void invalidDaysAndLoad() throws Exception {
        create(BODY.replace("[6,0]", "[7]")).andExpect(status().isBadRequest());
        create(BODY.replace("{", "{\"loadLevel\":\"unknown\",")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("custom이 아닌 계획에는 내 유형 ID를 지정할 수 없다")
    void unavailableCategory() throws Exception {
        create(BODY.replace("{", "{\"categoryId\":1,")).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"credits,12.9", "startWeek,1.7", "endWeek,16.9", "studyDays,[6.8]"})
    @DisplayName("학점·주차·요일의 소수점 입력은 정수로 잘라 저장하지 않고 거절한다")
    void rejectFraction(String field, String value) throws Exception {
        String body = """
                {"title":"수학","type":"class","priority":"high","hoursPerWeek":3.5,
                 "credits":%s,"startWeek":%s,"endWeek":%s,"studyDays":%s}
                """.formatted(field.equals("credits") ? value : "3", field.equals("startWeek") ? value : "1",
                        field.equals("endWeek") ? value : "16", field.equals("studyDays") ? value : "[6]");
        create(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        assertThat(plans.existsByUserIdAndSemesterId(userId, semesterId)).isFalse();
    }

    @Test
    @DisplayName("개강일이 없는 학기에서 날짜로 등록하면 기간 오류를 반환한다")
    void missingStartDate() throws Exception {
        create("""
                {"title":"발표","type":"project","startDate":"2026-03-08","endDate":"2026-03-09",
                 "hoursPerWeek":0.5,"priority":"normal"}
                """).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
    }

    @Test
    @DisplayName("프로필에 현재 학기가 없으면 목록과 등록 모두 학기 없음 오류를 반환한다")
    void missingSemester() throws Exception {
        em.flush();
        em.createNativeQuery("UPDATE profiles SET current_semester_id = NULL WHERE user_id = :id")
                .setParameter("id", userId).executeUpdate();
        em.clear();

        mvc.perform(get("/plans").header("Authorization", auth)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
        create(BODY).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
    }
}
