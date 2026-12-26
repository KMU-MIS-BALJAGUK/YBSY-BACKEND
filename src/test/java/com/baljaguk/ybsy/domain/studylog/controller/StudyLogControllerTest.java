package com.baljaguk.ybsy.domain.studylog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.certificate.CertificateFixture;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.studylog.entity.StudyLog;
import com.baljaguk.ybsy.domain.studylog.repository.StudyLogRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

/** 학습 기록 (원본 logs.ts, study_logs RLS). 실제 요청(MockMvc)으로 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StudyLogControllerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 9, 1);

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterService semesterService;
    @Autowired private PlanRepository planRepository;
    @Autowired private CertificateRepository certificateRepository;
    @Autowired private StudyLogRepository studyLogRepository;
    @Autowired private EntityManager entityManager;

    private User me;
    private User other;
    private Long planId;

    @BeforeEach
    void setUp() throws Exception {
        me = signUp("log-me", "log-me@example.com");
        other = signUp("log-other", "log-other@example.com");
        planId = createPlan(me);
    }

    // ── PUT /logs ────────────────────────────────────────

    @Test
    @DisplayName("계획의 하루치 공부 시간을 저장하면 200 이고 저장한 기록을 돌려준다")
    void savePlanLog() throws Exception {
        save(me, planBody(planId, DAY, "1.25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.date").value("2026-09-01"))
                .andExpect(jsonPath("$.planId").value(planId))
                .andExpect(jsonPath("$.certificateId").doesNotExist())
                .andExpect(jsonPath("$.hours").value(1.25));
    }

    @Test
    @DisplayName("같은 날 같은 계획을 다시 저장하면 한 줄을 유지하고 시간만 덮어쓴다")
    void overwriteSameDay() throws Exception {
        save(me, planBody(planId, DAY, "1")).andExpect(status().isOk());
        flushAndClear();

        save(me, planBody(planId, DAY, "0")).andExpect(status().isOk());
        flushAndClear();

        assertThat(logsOf(me)).singleElement()
                .satisfies(log -> assertThat(log.getHours()).isEqualByComparingTo("0"));
    }

    @Test
    @DisplayName("공용 자격증은 선택하지 않았어도 기록할 수 있고, 다시 저장하면 덮어쓴다")
    void saveCertificateLog() throws Exception {
        Long certificateId = certificate(null);

        save(me, certificateBody(certificateId, "2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.certificateId").value(certificateId))
                .andExpect(jsonPath("$.planId").doesNotExist());
        save(me, certificateBody(certificateId, "3")).andExpect(status().isOk());

        flushAndClear();
        assertThat(logsOf(me)).singleElement()
                .satisfies(log -> assertThat(log.getHours()).isEqualByComparingTo("3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "24.01", "1.234", "null"})
    @DisplayName("공부 시간이 0~24시간, 소수 둘째 자리 범위를 벗어나면 400")
    void invalidHours(String hours) throws Exception {
        save(me, planBody(planId, DAY, hours))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("hours"));
    }

    @Test
    @DisplayName("계획과 자격증을 둘 다 보내거나 둘 다 빼면 400")
    void exactlyOneTarget() throws Exception {
        String both = "{\"date\":\"2026-09-01\",\"planId\":%d,\"certificateId\":%d,\"hours\":1}"
                .formatted(planId, certificate(null));
        for (String body : new String[]{both, "{\"date\":\"2026-09-01\",\"hours\":1}"}) {
            save(me, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("exactlyOneTarget"));
        }
    }

    @Test
    @DisplayName("남의 계획, 남이 추가한 자격증, 없는 계획에는 기록할 수 없고 404")
    void cannotLogOthersTarget() throws Exception {
        save(me, planBody(createPlan(other), DAY, "1")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        save(me, certificateBody(certificate(other.getId()), "1")).andExpect(status().isNotFound());
        save(me, planBody(999_999L, DAY, "1")).andExpect(status().isNotFound());

        assertThat(logsOf(me)).isEmpty();
    }

    @Test
    @DisplayName("지난 학기로 넘어간 계획에는 기록할 수 없다")
    void cannotLogOtherSemesterPlan() throws Exception {
        moveToNewSemester(me);

        save(me, planBody(planId, DAY, "1")).andExpect(status().isNotFound());
    }

    // ── GET /logs ────────────────────────────────────────

    @Test
    @DisplayName("기간 양 끝을 포함해 날짜순으로 조회하고, 기간을 생략한 쪽은 제한하지 않는다")
    void listByPeriod() throws Exception {
        for (int day : new int[]{4, 1, 3, 2}) {
            save(me, planBody(planId, LocalDate.of(2026, 9, day), "1")).andExpect(status().isOk());
        }

        call(get("/logs").param("from", "2026-09-02").param("to", "2026-09-03"), me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].date").value("2026-09-02"))
                .andExpect(jsonPath("$[1].date").value("2026-09-03"));
        call(get("/logs").param("from", "2026-09-04"), me).andExpect(jsonPath("$.length()").value(1));
        call(get("/logs").param("to", "2026-09-03"), me).andExpect(jsonPath("$.length()").value(3));
        call(get("/logs"), me).andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].date").value("2026-09-01"));
    }

    @Test
    @DisplayName("다른 사용자와 다른 학기의 기록은 목록에 나오지 않는다")
    void listOnlyMineInCurrentSemester() throws Exception {
        save(other, planBody(createPlan(other), DAY, "1")).andExpect(status().isOk());
        call(get("/logs"), me).andExpect(jsonPath("$.length()").value(0));

        save(me, planBody(planId, DAY, "1")).andExpect(status().isOk());
        moveToNewSemester(me);
        call(get("/logs"), me).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("시작일이 종료일보다 늦거나 날짜 형식이 틀리면 400")
    void invalidPeriod() throws Exception {
        call(get("/logs").param("from", "2026-09-02").param("to", "2026-09-01"), me)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        call(get("/logs").param("from", "09/01"), me).andExpect(status().isBadRequest());
    }

    // ── DELETE /logs/{id} ────────────────────────────────

    @Test
    @DisplayName("내 기록을 지우면 204 이고, 다시 지우면 404")
    void deleteLog() throws Exception {
        save(me, planBody(planId, DAY, "1")).andExpect(status().isOk());
        Long id = logsOf(me).getFirst().getId();

        call(delete("/logs/{id}", id), me).andExpect(status().isNoContent());
        flushAndClear();

        assertThat(logsOf(me)).isEmpty();
        call(delete("/logs/{id}", id), me).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("남의 기록과 다른 학기의 내 기록은 지울 수 없고 404")
    void cannotDeleteOthersOrPastLog() throws Exception {
        save(me, planBody(planId, DAY, "1")).andExpect(status().isOk());
        Long id = logsOf(me).getFirst().getId();

        call(delete("/logs/{id}", id), other).andExpect(status().isNotFound());
        moveToNewSemester(me);
        call(delete("/logs/{id}", id), me).andExpect(status().isNotFound());

        assertThat(studyLogRepository.findById(id)).isPresent();
    }

    @Test
    @DisplayName("토큰이 없으면 조회·저장·삭제 모두 401")
    void withoutToken() throws Exception {
        mockMvc.perform(get("/logs")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/logs").contentType(MediaType.APPLICATION_JSON).content(planBody(planId, DAY, "1")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/logs/1")).andExpect(status().isUnauthorized());
    }

    // ── 다른 도메인과의 연동 ─────────────────────────────

    @Test
    @DisplayName("계획을 지우면 그 계획의 기록도 지워진다")
    void deletePlanDeletesLogs() throws Exception {
        save(me, planBody(planId, DAY, "1")).andExpect(status().isOk());
        flushAndClear();

        call(delete("/plans/{id}", planId), me).andExpect(status().isNoContent());
        flushAndClear();

        assertThat(logsOf(me)).isEmpty();
    }

    @Test
    @DisplayName("개강일과 계획이 없어도 기록이 있는 학기는 전환할 때 지우지 않는다")
    void keepDraftWithLogs() throws Exception {
        // given: 계획 없이 자격증 기록만 있는 학기
        call(delete("/plans/{id}", planId), me).andExpect(status().isNoContent());
        save(me, certificateBody(certificate(null), "1")).andExpect(status().isOk());
        Long leaving = currentSemesterOf(me);
        Long target = semesterRepository.save(Semester.empty(me.getId())).getId();

        // when
        call(post("/semesters/{id}/switch", target), me).andExpect(status().isNoContent());

        // then
        flushAndClear();
        assertThat(semesterRepository.findById(leaving)).isPresent();
        assertThat(logsOf(me)).hasSize(1);
    }

    // ── 도우미 ───────────────────────────────────────────

    private User signUp(String sub, String email) {
        User user = userRepository.save(User.ofGoogle(sub, email));
        Profile profile = profileRepository.save(Profile.createFor(user));
        profile.changeCurrentSemester(semesterService.createFirstSemester(user.getId()));
        return user;
    }

    private Long createPlan(User user) throws Exception {
        call(post("/plans").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"수학","type":"class","credits":3,"startWeek":1,"endWeek":8,
                 "hoursPerWeek":3.5,"priority":"high"}
                """), user).andExpect(status().isCreated());
        return planRepository.findAll().stream().filter(plan -> user.getId().equals(plan.getUserId()))
                .map(Plan::getId).findFirst().orElseThrow();
    }

    private Long certificate(Long ownerId) {
        return certificateRepository.save(
                CertificateFixture.round("기록 시험", "1회", LocalDate.of(2027, 3, 1), ownerId)).getId();
    }

    private void moveToNewSemester(User user) {
        Long next = semesterRepository.save(Semester.empty(user.getId())).getId();
        profileRepository.findByUserId(user.getId()).orElseThrow().changeCurrentSemester(next);
        flushAndClear();
    }

    private Long currentSemesterOf(User user) {
        return profileRepository.findByUserId(user.getId()).orElseThrow().getCurrentSemesterId();
    }

    private List<StudyLog> logsOf(User user) {
        return studyLogRepository.findAll().stream().filter(log -> user.getId().equals(log.getUserId())).toList();
    }

    private String planBody(Long id, LocalDate date, String hours) {
        return "{\"date\":\"%s\",\"planId\":%d,\"hours\":%s}".formatted(date, id, hours);
    }

    private String certificateBody(Long id, String hours) {
        return "{\"date\":\"%s\",\"certificateId\":%d,\"hours\":%s}".formatted(DAY, id, hours);
    }

    private ResultActions save(User as, String body) throws Exception {
        return call(put("/logs").contentType(MediaType.APPLICATION_JSON).content(body), as);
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
