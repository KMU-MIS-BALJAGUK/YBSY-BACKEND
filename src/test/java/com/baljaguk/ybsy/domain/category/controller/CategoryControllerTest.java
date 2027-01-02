package com.baljaguk.ybsy.domain.category.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.category.dto.CategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.CategoryResponse;
import com.baljaguk.ybsy.domain.category.service.CategoryService;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 내 유형과 계획 연결. DB 의 SET NULL·CASCADE 와 동시 요청을 봐야 해서 @Transactional 없이 직접 정리한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterService semesterService;
    @Autowired private CategoryService categoryService;
    @Autowired private PlanService planService;
    @Autowired private JdbcTemplate jdbc;

    private final List<Long> userIds = new ArrayList<>();
    private Long me;
    private Long other;

    @BeforeEach
    void setUp() {
        me = signUp("category-me");
        other = signUp("category-other");
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteAllById(userIds);
    }

    // ── 목록 · 추가 · 삭제 ───────────────────────────────

    @Test
    @DisplayName("추가한 유형은 공백을 뺀 이름으로 저장되고, 만든 순서로 내 것만 나온다")
    void createAndList() throws Exception {
        call(post("/categories"), me, "{\"name\":\"  알바 \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("알바"));
        add(me, "가족 행사");
        add(other, "남의 유형");

        call(get("/categories"), me, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("알바"))
                .andExpect(jsonPath("$[1].name").value("가족 행사"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"   \"}", "{\"name\":\"열한글자가넘는유형이름\"}"})
    @DisplayName("이름이 없거나 비었거나 10자를 넘으면 400")
    void invalidName(String body) throws Exception {
        call(post("/categories"), me, body)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("이름은 10자까지 된다")
    void maxLengthName() throws Exception {
        call(post("/categories"), me, "{\"name\":\"" + "가".repeat(10) + "\"}").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("내 유형끼리 이름이 같으면 409, 다른 사용자와 같은 이름은 된다")
    void duplicatedName() throws Exception {
        add(other, "알바");
        call(post("/categories"), me, "{\"name\":\"알바\"}").andExpect(status().isCreated());

        call(post("/categories"), me, "{\"name\":\" 알바\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_NAME_DUPLICATED"));
    }

    @Test
    @DisplayName("11번째 유형은 409, 하나를 지우면 다시 추가할 수 있다")
    void limit() throws Exception {
        Long first = add(me, "유형0");
        for (int i = 1; i < 10; i++) add(me, "유형" + i);

        call(post("/categories"), me, "{\"name\":\"하나 더\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATEGORY_LIMIT_EXCEEDED"));

        call(delete("/categories/{id}", first), me, null).andExpect(status().isNoContent());
        call(post("/categories"), me, "{\"name\":\"하나 더\"}").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("9개일 때 동시에 4번 추가해도 1개만 성공한다")
    void concurrentLimit() throws Exception {
        for (int i = 0; i < 9; i++) add(me, "유형" + i);

        assertThat(runTogether(4, i -> "동시" + i, ErrorCode.CATEGORY_LIMIT_EXCEEDED)).isEqualTo(1);
        assertThat(categoryService.list(me)).hasSize(10);
    }

    @Test
    @DisplayName("같은 이름을 동시에 4번 추가하면 1개만 성공하고 나머지는 이름 중복이다")
    void concurrentSameName() throws Exception {
        assertThat(runTogether(4, i -> "알바", ErrorCode.CATEGORY_NAME_DUPLICATED)).isEqualTo(1);
        assertThat(categoryService.list(me)).hasSize(1);
    }

    @Test
    @DisplayName("다른 사용자의 유형이나 없는 유형을 지우려 하면 404 이고 지워지지 않는다")
    void cannotDeleteOthers() throws Exception {
        Long others = add(other, "남의 유형");

        for (Long id : List.of(others, 999_999L)) {
            call(delete("/categories/{id}", id), me, null)
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
        }
        assertThat(categoryService.list(other)).hasSize(1);
    }

    @Test
    @DisplayName("토큰 없이 부르면 401")
    void withoutToken() throws Exception {
        mockMvc.perform(get("/categories")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/categories").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"알바\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/categories/1")).andExpect(status().isUnauthorized());
    }

    // ── 계획 연결 ────────────────────────────────────────

    @Test
    @DisplayName("계획을 내 유형으로 등록할 수 있고, categoryId 가 없는 custom 계획은 기타다")
    void createPlanWithCategory() throws Exception {
        Long category = add(me, "알바");

        call(post("/plans"), me, plan("편의점", "custom", category))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("custom"))
                .andExpect(jsonPath("$.categoryId").value(category));
        call(post("/plans"), me, plan("이사", "custom", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").doesNotExist());
    }

    @Test
    @DisplayName("다른 사용자의 유형으로는 등록도 수정도 할 수 없고, 일괄 등록은 전부 취소된다")
    void planWithOthersCategory() throws Exception {
        Long others = add(other, "남의 유형");
        Long mine = add(me, "알바");

        call(post("/plans"), me, plan("하나", "custom", others))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
        call(post("/plans/bulk"), me,
                "{\"plans\":[" + plan("둘", "custom", mine) + "," + plan("셋", "custom", others) + "]}")
                .andExpect(status().isNotFound());
        assertThat(planService.list(me)).isEmpty();

        Long planId = addPlan("넷", mine);
        call(patch("/plans/{id}", planId), me, "{\"categoryId\":" + others + "}").andExpect(status().isNotFound());
        assertThat(planService.get(me, planId).categoryId()).isEqualTo(mine);
    }

    @Test
    @DisplayName("custom 이 아닌 계획에는 내 유형을 지정할 수 없다")
    void categoryOnlyForCustom() throws Exception {
        Long category = add(me, "알바");

        call(post("/plans"), me, plan("동아리", "activity", category)).andExpect(status().isBadRequest());

        call(post("/plans"), me, plan("동아리", "activity", null)).andExpect(status().isCreated());
        Long planId = planService.list(me).getFirst().id();
        call(patch("/plans/{id}", planId), me, "{\"categoryId\":" + category + "}").andExpect(status().isBadRequest());
        call(patch("/plans/{id}", planId), me, "{\"type\":\"custom\",\"categoryId\":" + category + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(category));
    }

    @Test
    @DisplayName("수정할 때 categoryId 를 생략하면 유지, null 이면 기타, 다른 유형으로 바꾸면 연결이 풀린다")
    void updateCategory() throws Exception {
        Long alba = add(me, "알바");
        Long family = add(me, "가족");
        Long planId = addPlan("주말", alba);

        call(patch("/plans/{id}", planId), me, "{\"title\":\"주말 일정\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").value(alba));
        call(patch("/plans/{id}", planId), me, "{\"categoryId\":" + family + "}")
                .andExpect(jsonPath("$.categoryId").value(family));
        call(patch("/plans/{id}", planId), me, "{\"categoryId\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("custom"))
                .andExpect(jsonPath("$.categoryId").doesNotExist());

        call(patch("/plans/{id}", planId), me, "{\"categoryId\":" + family + "}").andExpect(status().isOk());
        call(patch("/plans/{id}", planId), me, "{\"type\":\"project\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoryId").doesNotExist());
        call(patch("/plans/{id}", planId), me, "{\"type\":\"custom\",\"categoryId\":1.5}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("유형을 지우면 지난 학기까지 그 계획은 남고 기타가 된다. 다른 유형의 계획은 그대로다")
    void deleteKeepsPlans() throws Exception {
        // given
        Long alba = add(me, "알바");
        Long family = add(me, "가족");
        Long oldPlan = addPlan("지난 학기 알바", alba);
        Long oldSemester = semesterService.currentForPlans(me).id();
        Long newSemester = semesterRepository.save(Semester.empty(me)).getId();
        semesterService.switchSemester(me, newSemester);
        Long albaPlan = addPlan("편의점", alba);
        Long familyPlan = addPlan("제사", family);

        // when
        call(delete("/categories/{id}", alba), me, null).andExpect(status().isNoContent());

        // then
        assertThat(planService.get(me, albaPlan)).extracting(PlanResponse::type, PlanResponse::categoryId)
                .containsExactly(PlanType.CUSTOM, null);
        assertThat(planService.get(me, familyPlan).categoryId()).isEqualTo(family);
        semesterService.switchSemester(me, oldSemester);
        assertThat(planService.get(me, oldPlan).categoryId()).isNull();
    }

    @Test
    @DisplayName("유형을 쓰는 계획이 있어도 탈퇴할 수 있고 유형도 함께 지워진다")
    void deletedWithUser() {
        addPlan("편의점", add(me, "알바"));

        userRepository.deleteById(me);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plan_categories WHERE user_id = ?", Integer.class, me)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plans WHERE user_id = ?", Integer.class, me)).isZero();
    }

    @Test
    @DisplayName("DB 도 빈 이름과 같은 이름을 막는다")
    void databaseConstraints() {
        String sql = "INSERT INTO plan_categories (user_id, name, created_at, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)";
        jdbc.update(sql, me, "알바");

        assertThatThrownBy(() -> jdbc.update(sql, me, "알바")).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update(sql, me, "  ")).isInstanceOf(DataIntegrityViolationException.class);
    }

    // ── 도우미 ───────────────────────────────────────────

    private interface NameOf {
        String get(int index);
    }

    /** 동시에 추가하고 성공한 수를 돌려준다. 실패는 모두 expected 여야 한다. */
    private int runTogether(int count, NameOf nameOf, ErrorCode expected) throws Exception {
        int success = 0;
        try (var pool = Executors.newFixedThreadPool(count)) {
            var start = new CountDownLatch(1);
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String name = nameOf.get(i);
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        add(me, name);
                        return true;
                    } catch (BusinessException e) {
                        assertThat(e.getErrorCode()).isEqualTo(expected);
                        return false;
                    }
                }));
            }
            start.countDown();
            for (Future<Boolean> result : results) {
                if (result.get(10, TimeUnit.SECONDS)) success++;
            }
        }
        return success;
    }

    private Long signUp(String name) {
        User user = userRepository.save(User.ofGoogle(name, name + "@example.com"));
        userIds.add(user.getId());
        Profile profile = Profile.createFor(user);
        profile.changeCurrentSemester(semesterService.createFirstSemester(user.getId()));
        profileRepository.save(profile);
        return user.getId();
    }

    private Long add(Long userId, String name) {
        CategoryResponse created = categoryService.create(userId, new CategoryCreateRequest(name));
        return created.id();
    }

    private Long addPlan(String title, Long categoryId) {
        try {
            call(post("/plans"), me, plan(title, "custom", categoryId)).andExpect(status().isCreated());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return planService.list(me).stream().filter(p -> p.title().equals(title)).findFirst().orElseThrow().id();
    }

    private static String plan(String title, String type, Long categoryId) {
        return """
                {"title":"%s","type":"%s","categoryId":%s,"startWeek":1,"endWeek":16,"hoursPerWeek":2,"priority":"normal"}"""
                .formatted(title, type, categoryId);
    }

    private ResultActions call(MockHttpServletRequestBuilder request, Long userId, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtTokenProvider.issue(userId).value());
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body);
        return mockMvc.perform(request);
    }
}
