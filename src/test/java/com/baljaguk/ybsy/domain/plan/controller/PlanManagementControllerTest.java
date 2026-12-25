package com.baljaguk.ybsy.domain.plan.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlanManagementControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired SemesterService semesters;
    @Autowired SemesterRepository semesterRepository;
    @Autowired PlanRepository plans;
    @Autowired JwtTokenProvider tokens;
    Long userId;
    Long semesterId;
    Long otherId;
    String auth;
    String otherAuth;
    static final String PLAN = """
            {"title":"수학","type":"class","credits":3,"startWeek":1,"endWeek":8,
             "hoursPerWeek":3.5,"priority":"high","studyDays":[0,6],"examOnly":"final"}
            """;

    @BeforeEach void setup() {
        User user = user();
        userId = user.getId();
        semesterId = semesters.createFirstSemester(userId);
        Profile profile = Profile.createFor(user); profile.changeCurrentSemester(semesterId); profiles.saveAndFlush(profile);
        auth = "Bearer " + tokens.issue(userId).value();
        User other = user(); otherId = other.getId();
        Long otherSemester = semesters.createFirstSemester(otherId);
        Profile otherProfile = Profile.createFor(other); otherProfile.changeCurrentSemester(otherSemester); profiles.saveAndFlush(otherProfile);
        otherAuth = "Bearer " + tokens.issue(otherId).value();
    }

    private User user() {
        String id = UUID.randomUUID().toString();
        return users.save(User.ofGoogle("plan-management-" + id, id + "@example.com"));
    }

    @AfterEach void cleanup() {
        for (Long id : new Long[]{userId, otherId}) {
            jdbc.update("DELETE FROM plans WHERE user_id = ?", id);
            jdbc.update("DELETE FROM profiles WHERE user_id = ?", id);
            jdbc.update("DELETE FROM semesters WHERE user_id = ?", id);
            jdbc.update("DELETE FROM users WHERE id = ?", id);
        }
    }

    private Long create() throws Exception {
        mvc.perform(post("/plans").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(PLAN)).andExpect(status().isCreated());
        return plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId).getFirst().getId();
    }

    @Test @DisplayName("다른 사용자의 계획은 조회·수정·중단·재시작·삭제할 수 없다")
    void ownership() throws Exception {
        Long id = create();
        mvc.perform(get("/plans/{id}", id).header("Authorization", otherAuth)).andExpect(status().isNotFound());
        mvc.perform(patch("/plans/{id}", id).header("Authorization", otherAuth).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"남의 계획\"}")) .andExpect(status().isNotFound());
        mvc.perform(post("/plans/{id}/stop", id).header("Authorization", otherAuth)).andExpect(status().isNotFound());
        mvc.perform(post("/plans/{id}/restart", id).header("Authorization", otherAuth)).andExpect(status().isNotFound());
        mvc.perform(delete("/plans/{id}", id).header("Authorization", otherAuth)).andExpect(status().isNotFound());
        assertThat(plans.existsById(id)).isTrue();
    }

    @Test @DisplayName("본인 계획을 조회·수정하고 중단 후 재시작하고 삭제한다")
    void lifecycle() throws Exception {
        Long id = create();
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth)).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("수학"));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"변경\",\"examOnly\":null,\"studyDays\":[1,6]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("변경"))
                .andExpect(jsonPath("$.examOnly").doesNotExist()).andExpect(jsonPath("$.studyDays[0]").value(1));
        mvc.perform(post("/plans/{id}/stop", id).header("Authorization", auth)).andExpect(status().isOk()).andExpect(jsonPath("$.stoppedAt").isNotEmpty());
        mvc.perform(post("/plans/{id}/restart", id).header("Authorization", auth)).andExpect(status().isOk()).andExpect(jsonPath("$.stoppedAt").doesNotExist());
        mvc.perform(delete("/plans/{id}", id).header("Authorization", auth)).andExpect(status().isNoContent());
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth)).andExpect(status().isNotFound());
    }

    @Test @DisplayName("중단을 반복하면 최초 중단 시각을 유지하고 재시작을 반복해도 정상 처리한다")
    void stopAndRestartAreIdempotent() throws Exception {
        Long id = create();
        mvc.perform(post("/plans/{id}/stop", id).header("Authorization", auth)).andExpect(status().isOk());
        var stoppedAt = plans.findById(id).orElseThrow().getStoppedAt();
        assertThat(stoppedAt).isNotNull();

        mvc.perform(post("/plans/{id}/stop", id).header("Authorization", auth)).andExpect(status().isOk());
        assertThat(plans.findById(id).orElseThrow().getStoppedAt()).isEqualTo(stoppedAt);
        mvc.perform(post("/plans/{id}/restart", id).header("Authorization", auth)).andExpect(status().isOk());
        mvc.perform(post("/plans/{id}/restart", id).header("Authorization", auth)).andExpect(status().isOk());
        assertThat(plans.findById(id).orElseThrow().getStoppedAt()).isNull();
    }

    @Test @DisplayName("개강일이 설정된 학기에서 날짜 기간을 수정하면 주차와 날짜가 함께 바뀐다")
    void updatePeriodByDates() throws Exception {
        Long id = create();
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"semesterStart":"2027-03-01","midtermWeek":8,"finalWeek":15,"studyStyle":"steady",
                         "monHours":1,"tueHours":0,"wedHours":0,"thuHours":0,"friHours":0,"satHours":0,"sunHours":0}
                        """))
                .andExpect(status().isOk());

        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2027-03-08\",\"endDate\":\"2027-03-21\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startWeek").value(2))
                .andExpect(jsonPath("$.endWeek").value(3)).andExpect(jsonPath("$.startDate").value("2027-03-08"))
                .andExpect(jsonPath("$.endDate").value("2027-03-21"));

        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2027-03-08\",\"endDate\":\"2027-03-21\",\"startWeek\":2,\"endWeek\":3}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startWeek").value(2))
                .andExpect(jsonPath("$.endDate").value("2027-03-21"));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2027-03-08\",\"endDate\":\"2027-03-21\",\"startWeek\":1,\"endWeek\":3}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2027-03-08\",\"endDate\":\"2027-03-21\",\"startWeek\":2}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startWeek").value(2))
                .andExpect(jsonPath("$.endWeek").value(3)).andExpect(jsonPath("$.startDate").value("2027-03-08"));

        // 수정으로 저장한 날짜도 이후 개강일 변경에 따라 재계산된다.
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"semesterStart":"2027-03-08","midtermWeek":8,"finalWeek":15,"studyStyle":"steady",
                         "monHours":1,"tueHours":0,"wedHours":0,"thuHours":0,"friHours":0,"satHours":0,"sunHours":0}
                        """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recalculatedPlanCount").value(1));
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startWeek").value(1))
                .andExpect(jsonPath("$.endWeek").value(2)).andExpect(jsonPath("$.startDate").value("2027-03-08"));
    }

    @Test @DisplayName("일괄 등록 중 중복 제목이 있으면 앞에서 등록한 계획도 저장되지 않는다")
    void bulkRollsBack() throws Exception {
        String body = "{\"plans\":[" + PLAN + "," + PLAN + "]}";
        mvc.perform(post("/plans/bulk").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_TITLE_DUPLICATED"));
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
    }

    @Test @DisplayName("일괄 등록은 모두 저장하고 생성된 목록을 반환한다")
    void bulkCreates() throws Exception {
        String body = "{\"plans\":[" + PLAN + "," + PLAN.replace("수학", "영어") + "]}";
        mvc.perform(post("/plans/bulk").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(2));
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isEqualTo(2);
    }

    @Test @DisplayName("다른 학기의 계획은 같은 사용자도 단건 조회하거나 수정하지 못한다")
    void differentSemester() throws Exception {
        Long id = create();
        Long next = semesterRepository.saveAndFlush(Semester.empty(userId)).getId();
        semesters.switchSemester(userId, next);
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth)).andExpect(status().isNotFound());
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"변경\"}")).andExpect(status().isNotFound());
    }

    @Test @DisplayName("기존 계획을 포함해 30개를 초과하는 일괄 등록은 모두 거절한다")
    void bulkLimitIncludesExisting() throws Exception {
        create();
        String body = java.util.stream.IntStream.range(0, 30).mapToObj(i -> PLAN.replace("수학", "계획" + i))
                .collect(java.util.stream.Collectors.joining(",", "{\"plans\":[", "]}"));
        mvc.perform(post("/plans/bulk").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_LIMIT_EXCEEDED"));
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isEqualTo(1);
    }

    @Test @DisplayName("수정한 제목이 같은 학기의 다른 계획과 같으면 거절한다")
    void rejectsDuplicateTitleOnUpdate() throws Exception {
        Long id = create();
        mvc.perform(post("/plans").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(PLAN.replace("수학", "영어")))
                .andExpect(status().isCreated());
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\" 영어 \"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_TITLE_DUPLICATED"));
    }

    @Test @DisplayName("학점과 기간의 잘못된 부분 수정은 저장하지 않는다")
    void invalidPatch() throws Exception {
        Long id = create();
        for (String json : new String[]{"{\"credits\":3.5}", "{\"credits\":\"3\"}", "{\"hoursPerWeek\":1.2}", "{\"startWeek\":3}", "{\"studyDays\":[0,0]}"}) {
            mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth)).andExpect(jsonPath("$.credits").value(3)).andExpect(jsonPath("$.startWeek").value(1));
    }

    @Test @DisplayName("수정 시 요일 생략은 기존 값을 유지하고 null과 빈 배열은 요일을 비운다")
    void updateStudyDays() throws Exception {
        Long id = create();
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"요일 유지\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyDays.length()").value(2));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyDays\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyDays.length()").value(0));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyDays\":[1,4]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyDays.length()").value(2));
        for (String bad : new String[]{"[1,1]", "[7]", "[1.5]", "[null]", "\"1\""}) {
            mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"studyDays\":" + bad + "}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyDays\":[7]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("studyDaysValid"));
        mvc.perform(get("/plans/{id}", id).header("Authorization", auth))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyDays.length()").value(2));
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"studyDays\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyDays.length()").value(0));
    }

    @Test @DisplayName("일괄 등록은 일치하는 날짜와 주차를 함께 받고 불일치하면 전체를 취소한다")
    void bulkWithDatesAndWeeks() throws Exception {
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"semesterStart":"2027-03-01","midtermWeek":8,"finalWeek":15,"studyStyle":"steady",
                         "monHours":1,"tueHours":0,"wedHours":0,"thuHours":0,"friHours":0,"satHours":0,"sunHours":0}
                        """))
                .andExpect(status().isOk());
        String dated = PLAN.replace("\"endWeek\":8", "\"endWeek\":8,\"startDate\":\"2027-03-01\",\"endDate\":\"2027-04-25\"");
        String bad = dated.replace("수학", "불일치").replace("\"endWeek\":8", "\"endWeek\":7");
        mvc.perform(post("/plans/bulk").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"plans\":[" + dated + "," + bad + "]}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
        assertThat(plans.countByUserIdAndSemesterId(userId, semesterId)).isZero();
        mvc.perform(post("/plans/bulk").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"plans\":[" + dated + "]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$[0].startDate").value("2027-03-01"))
                .andExpect(jsonPath("$[0].endWeek").value(8));
    }

    @Test @DisplayName("단건 등록과 수정은 일치하는 날짜·주차와 학기에 일부 걸친 날짜를 받는다")
    void singleCreateAndUpdateWithClippedDates() throws Exception {
        mvc.perform(put("/semesters/current").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"semesterStart":"2027-03-01","midtermWeek":8,"finalWeek":15,"studyStyle":"steady",
                         "monHours":1,"tueHours":0,"wedHours":0,"thuHours":0,"friHours":0,"satHours":0,"sunHours":0}
                        """)).andExpect(status().isOk());
        String body = PLAN.replace("\"endWeek\":8", "\"endWeek\":8,\"startDate\":\"2027-02-25\",\"endDate\":\"2027-04-25\"");
        mvc.perform(post("/plans").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.startWeek").value(1))
                .andExpect(jsonPath("$.startDate").value("2027-02-25"));
        Long id = plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId).getFirst().getId();
        mvc.perform(patch("/plans/{id}", id).header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2027-02-25\",\"endDate\":\"2027-04-25\",\"startWeek\":1,\"endWeek\":8}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.startWeek").value(1));
        mvc.perform(post("/plans").header("Authorization", auth).contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("수학", "불일치").replace("\"endWeek\":8", "\"endWeek\":7")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PLAN_INVALID_PERIOD"));
    }

    @Test @DisplayName("계획 수정 Swagger는 실제 입력 형식만 노출한다")
    void updateSwaggerSchema() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.PlanUpdateRequest.properties.credits.type", org.hamcrest.Matchers.hasItem("integer")))
                .andExpect(jsonPath("$.components.schemas.PlanUpdateRequest.properties.examOnly.type", org.hamcrest.Matchers.hasItem("string")))
                .andExpect(jsonPath("$.components.schemas.PlanUpdateRequest.properties.studyDays.type", org.hamcrest.Matchers.hasItem("array")))
                .andExpect(jsonPath("$.components.schemas.PlanUpdateRequest.properties.studyDays.items.type").value("integer"))
                .andExpect(jsonPath("$.components.schemas.PlanUpdateRequest.properties.hoursStepValid").doesNotExist());
    }
}
