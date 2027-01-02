package com.baljaguk.ybsy.domain.semester.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.entity.ExamOnly;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import com.baljaguk.ybsy.domain.semester.dto.SemesterResponse;
import com.baljaguk.ybsy.domain.semester.dto.SemesterSettingsRequest;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** POST /semesters/current/import. 실패하면 정말 롤백되는지 봐야 해서 @Transactional 없이 직접 정리한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SemesterImportControllerTest {

    private static final LocalDate START = LocalDate.of(2027, 3, 2);

    /** 원본 buildSemesterFile 이 만드는 모양 그대로 (쓰지 않는 칸 포함). */
    private static final String FILE = """
            {"kind":"hakgi-yebo-semester","version":1,"exported_at":"2026-12-20T01:02:03.000Z",
             "semester":{"semester_start":"2026-09-01","midterm_week":7,"final_week":14,"daily_hours":[1,2,3,4,5,6,7]},
             "categories":[{"name":"봉사"}],
             "plans":[
               {"title":"자료구조","type":"class","category":null,"credits":3,"no_exam":false,"exam_only":"final",
                "study_days":[0,3],"load_level":"normal","start_week":1,"end_week":16,"hours_per_week":4.5,"priority":"high"},
               {"title":"벽화 봉사","type":"custom","category":"봉사","credits":null,"no_exam":false,"exam_only":null,
                "study_days":null,"load_level":"custom","start_week":3,"end_week":9,"hours_per_week":2,"priority":"low"}],
             "summary":{"total_hours":80,"average_hours":5,"busiest_week":7,"busiest_hours":9,
                        "weeks":[{"week":1,"hours":4.5,"level":"sunny"}]}}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterService semesterService;
    @Autowired private PlanService planService;

    private final List<Long> userIds = new ArrayList<>();
    private Long me;

    @BeforeEach
    void setUp() {
        me = signUp("import-me");
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAllById(userIds);
    }

    @Test
    @DisplayName("파일의 계획이 지금 학기에 추가되고, 있던 계획은 그대로 남는다")
    void addsPlans() throws Exception {
        // given
        importFile(true, file(plan("원래 있던 계획", "project"))).andExpect(status().isOk());

        // when
        importFile(true, FILE).andExpect(status().isOk()).andExpect(jsonPath("$.importedPlanCount").value(2));

        // then: custom 은 활동으로, 날짜 없이 주차만
        assertThat(planService.list(me))
                .extracting(PlanResponse::title, PlanResponse::type, PlanResponse::startWeek, PlanResponse::endWeek)
                .containsExactlyInAnyOrder(
                        tuple("원래 있던 계획", PlanType.PROJECT, 2, 8),
                        tuple("자료구조", PlanType.CLASS, 1, 16),
                        tuple("벽화 봉사", PlanType.ACTIVITY, 3, 9));
        assertThat(findPlan("자료구조")).satisfies(plan -> {
            assertThat(plan.credits()).isEqualTo(3);
            assertThat(plan.examOnly()).isEqualTo(ExamOnly.FINAL);
            assertThat(plan.studyDays()).containsExactly(0, 3);
            assertThat(plan.hoursPerWeek()).isEqualByComparingTo("4.5");
            assertThat(plan.startDate()).isNull();
        });
    }

    @Test
    @DisplayName("withSettings 면 시험 주차와 요일별 시간만 바뀌고, 개강일과 공부 성향은 그대로다")
    void appliesSettings() throws Exception {
        // given
        finishSettings();

        // when
        importFile(true, FILE).andExpect(status().isOk());

        // then
        SemesterResponse current = current();
        assertThat(current.midtermWeek()).isEqualTo(7);
        assertThat(current.finalWeek()).isEqualTo(14);
        assertThat(hoursOf(current)).containsExactly(1, 2, 3, 4, 5, 6, 7);
        assertThat(current.semesterStart()).isEqualTo(START);
        assertThat(current.studyStyle()).isEqualTo(StudyStyle.CRAM);
    }

    @Test
    @DisplayName("withSettings 가 false 면 계획만 들어가고 설정은 그대로다")
    void keepsSettings() throws Exception {
        finishSettings();
        SemesterResponse before = current();

        importFile(false, FILE).andExpect(status().isOk());

        assertThat(current()).isEqualTo(before);
        assertThat(planService.list(me)).hasSize(2);
    }

    @Test
    @DisplayName("파일에 요일별 시간이 없으면 시험 주차만 바꾸고, 계획이 없는 파일도 받는다")
    void settingsOnlyWithoutDailyHours() throws Exception {
        finishSettings();

        importFile(true, file("").replace("[1,1,1,1,1,1,1]", "null"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importedPlanCount").value(0));

        assertThat(current().midtermWeek()).isEqualTo(6);
        assertThat(hoursOf(current())).containsOnly(8);
    }

    @Test
    @DisplayName("온보딩 전(개강일 없음)에도 불러올 수 있다")
    void beforeOnboarding() throws Exception {
        importFile(true, FILE).andExpect(status().isOk());

        assertThat(current().semesterStart()).isNull();
        assertThat(current().midtermWeek()).isEqualTo(7);
    }

    @Test
    @DisplayName("선택 칸이 없는 예전 파일, 거꾸로 된 주차, 겹친 요일은 원본처럼 다듬어 넣는다")
    void normalizesOldFile() throws Exception {
        importFile(false, file("""
                {"title":"옛 활동","type":"activity","category":null,"credits":2,"no_exam":true,"exam_only":"final",
                 "study_days":[1,1],"load_level":"low","start_week":9,"end_week":4,"hours_per_week":2,"priority":"low"},
                {"title":"옛 수업","type":"class","category":null,"credits":3,
                 "load_level":"low","start_week":1,"end_week":16,"hours_per_week":3,"priority":"low"}"""))
                .andExpect(status().isOk());

        assertThat(findPlan("옛 활동")).satisfies(plan -> {
            assertThat(plan.credits()).isNull();
            assertThat(plan.noExam()).isFalse();
            assertThat(plan.examOnly()).isNull();
            assertThat(plan.studyDays()).containsExactly(1);
            assertThat(plan.startWeek()).isEqualTo(4);
            assertThat(plan.endWeek()).isEqualTo(4);
        });
        assertThat(findPlan("옛 수업").noExam()).isFalse();
    }

    @Test
    @DisplayName("같은 파일을 두 번 불러오면 409 이고, 앞에 넣은 계획과 설정도 전부 취소된다")
    void duplicateTitleRollsBack() throws Exception {
        // given: 두 번째 계획만 제목이 겹친다
        finishSettings();
        importFile(false, file(plan("겹침", "activity"))).andExpect(status().isOk());
        SemesterResponse before = current();

        // when
        importFile(true, file(plan("새 계획", "activity") + "," + plan("겹침", "activity")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_TITLE_DUPLICATED"));

        // then
        assertThat(planService.list(me)).extracting(PlanResponse::title).containsExactly("겹침");
        assertThat(current()).isEqualTo(before);
    }

    @Test
    @DisplayName("있던 계획과 합쳐 30개까지는 되고, 넘으면 409 이며 아무것도 넣지 않는다")
    void limit() throws Exception {
        finishSettings();
        importFile(false, file(plans("가", 28))).andExpect(status().isOk());
        SemesterResponse before = current();

        importFile(true, file(plans("나", 3)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_LIMIT_EXCEEDED"));
        assertThat(planService.list(me)).hasSize(28);
        assertThat(current()).isEqualTo(before);

        importFile(false, file(plans("나", 2))).andExpect(status().isOk());
        assertThat(planService.list(me)).hasSize(30);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', value = {
            "\"hakgi-yebo-semester\"  | \"other-app\"",
            "\"version\":1            | \"version\":2",
            "\"version\":1            | \"v\":1",
            "\"type\":\"custom\"      | \"type\":\"party\"",
            "\"credits\":3            | \"credits\":null",
            "\"credits\":3            | \"credits\":13",
            "\"start_week\":3         | \"start_week\":3.5",
            "\"end_week\":16          | \"end_week\":17",
            "\"hours_per_week\":4.5   | \"hours_per_week\":4.3",
            "\"priority\":\"low\"     | \"priority\":\"none\"",
            "[1,2,3,4,5,6,7]          | [1,2,3]",
            "[1,2,3,4,5,6,7]          | [0,0,0,0,0,0,0]",
            "\"midterm_week\":7       | \"midterm_week\":14"})
    @DisplayName("파일 내용이 규칙에 맞지 않으면 400 이고 아무것도 넣지 않는다")
    void invalidFile(String from, String to) throws Exception {
        assertThat(FILE).contains(from);

        importFile(true, FILE.replace(from, to))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        assertThat(planService.list(me)).isEmpty();
    }

    @Test
    @DisplayName("설정을 가져오지 않으면 파일의 시험 주차 순서가 틀려도 계획은 들어간다")
    void ignoresUnusedSettings() throws Exception {
        importFile(false, FILE.replace("\"midterm_week\":7", "\"midterm_week\":14")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("내 다른 학기와 다른 사용자의 학기는 바뀌지 않는다")
    void othersUntouched() throws Exception {
        // given
        Long other = signUp("import-other");
        Long myOtherSemester = semesterRepository.save(Semester.empty(me)).getId();

        // when
        importFile(true, FILE).andExpect(status().isOk());

        // then
        assertThat(planService.list(other)).isEmpty();
        assertThat(semesterService.currentForPlans(other).midtermWeek()).isEqualTo(8);
        assertThat(semesterRepository.findById(myOtherSemester).orElseThrow().getMidtermWeek()).isEqualTo(8);
    }

    @Test
    @DisplayName("지금 학기가 없으면 404")
    void noCurrentSemester() throws Exception {
        User user = userRepository.save(User.ofGoogle("import-none", "import-none@example.com"));
        userIds.add(user.getId());
        profileRepository.save(Profile.createFor(user));

        importFileAs(user.getId(), false, FILE)
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
    }

    @Test
    @DisplayName("토큰 없이 부르면 401")
    void withoutToken() throws Exception {
        mockMvc.perform(post("/semesters/current/import").contentType(MediaType.APPLICATION_JSON).content(body(true, FILE)))
                .andExpect(status().isUnauthorized());
    }

    // ── 도우미 ───────────────────────────────────────────

    private Long signUp(String name) {
        User user = userRepository.save(User.ofGoogle(name, name + "@example.com"));
        userIds.add(user.getId());
        Profile profile = Profile.createFor(user);
        profile.changeCurrentSemester(semesterService.createFirstSemester(user.getId()));
        profileRepository.save(profile);
        return user.getId();
    }

    private void finishSettings() {
        semesterService.updateCurrentSettings(me,
                new SemesterSettingsRequest(START, 8, 15, StudyStyle.CRAM, 8, 8, 8, 8, 8, 8, 8));
    }

    private SemesterResponse current() {
        return semesterService.currentForPlans(me);
    }

    private static List<Integer> hoursOf(SemesterResponse s) {
        return List.of(s.monHours(), s.tueHours(), s.wedHours(), s.thuHours(), s.friHours(), s.satHours(), s.sunHours());
    }

    private PlanResponse findPlan(String title) {
        return planService.list(me).stream().filter(plan -> plan.title().equals(title)).findFirst().orElseThrow();
    }

    private static String plan(String title, String type) {
        return """
                {"title":"%s","type":"%s","category":null,"credits":null,"load_level":"normal",
                 "start_week":2,"end_week":8,"hours_per_week":2,"priority":"normal"}""".formatted(title, type);
    }

    private static String plans(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> plan(prefix + i, "activity")).collect(Collectors.joining(","));
    }

    private static String file(String plans) {
        return """
                {"kind":"hakgi-yebo-semester","version":1,"exported_at":"2026-12-20T01:02:03.000Z",
                 "semester":{"semester_start":null,"midterm_week":6,"final_week":12,"daily_hours":[1,1,1,1,1,1,1]},
                 "categories":[],"plans":[%s]}""".formatted(plans);
    }

    private static String body(boolean withSettings, String file) {
        return "{\"withSettings\":" + withSettings + ",\"file\":" + file + "}";
    }

    private ResultActions importFile(boolean withSettings, String file) throws Exception {
        return importFileAs(me, withSettings, file);
    }

    private ResultActions importFileAs(Long userId, boolean withSettings, String file) throws Exception {
        return mockMvc.perform(post("/semesters/current/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.issue(userId).value())
                .contentType(MediaType.APPLICATION_JSON).content(body(withSettings, file)));
    }
}
