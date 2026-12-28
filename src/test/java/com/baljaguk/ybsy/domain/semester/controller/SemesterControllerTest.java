package com.baljaguk.ybsy.domain.semester.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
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

/** 학기 목록·전환·다음 학기 시작 (원본 semesters.ts, switch_semester, start_next_semester). 실제 요청(MockMvc)으로 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SemesterControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SemesterService semesterService;
    @Autowired private EntityManager entityManager;

    // ── GET /semesters ───────────────────────────────────

    @Test
    @DisplayName("학기 목록은 개강일 순이고 설정 중인 학기는 맨 뒤이며, 지금 학기에만 current 가 붙는다")
    void listInDisplayOrder() throws Exception {
        // given: 첫 학기(설정 중) + 2026-09-01 학기 + 2026-03-02 학기
        User me = signUp("sub-1", "me@gmail.com");
        Long draft = currentSemesterOf(me);
        Long fall = addSemester(me, LocalDate.of(2026, 9, 1));
        Long spring = addSemester(me, LocalDate.of(2026, 3, 2));

        // when & then
        call(get("/semesters"), me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(spring))
                .andExpect(jsonPath("$[0].semesterStart").value("2026-03-02"))
                .andExpect(jsonPath("$[1].id").value(fall))
                .andExpect(jsonPath("$[2].id").value(draft))
                .andExpect(jsonPath("$[2].semesterStart").doesNotExist())
                .andExpect(jsonPath("$[2].current").value(true))
                .andExpect(jsonPath("$[0].current").value(false))
                .andExpect(jsonPath("$[2].studyStyle").value("steady"))
                .andExpect(jsonPath("$[2].midtermWeek").value(8));
    }

    @Test
    @DisplayName("학기 목록에는 내 학기만 나온다")
    void listOnlyMine() throws Exception {
        // given
        User me = signUp("sub-1", "me@gmail.com");
        signUp("sub-2", "other@gmail.com");

        // when & then
        call(get("/semesters"), me)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(currentSemesterOf(me)));
    }

    @Test
    @DisplayName("토큰 없이 학기 목록을 부르면 401")
    void listWithoutToken() throws Exception {
        mockMvc.perform(get("/semesters")).andExpect(status().isUnauthorized());
    }

    // ── POST /semesters/{id}/switch ──────────────────────

    @Test
    @DisplayName("학기를 바꾸면 204 이고 지금 학기가 바뀐다")
    void switchSemester() throws Exception {
        // given: 지금 학기에 개강일이 있어서 떠나도 지워지지 않는 경우
        User me = signUp("sub-1", "me@gmail.com");
        Long first = currentSemesterOf(me);
        setStartDate(first, LocalDate.of(2026, 3, 2));
        Long next = addSemester(me, LocalDate.of(2026, 9, 1));

        // when
        call(post("/semesters/{id}/switch", next), me).andExpect(status().isNoContent());

        // then
        flushAndClear();
        assertThat(currentSemesterOf(me)).isEqualTo(next);
        assertThat(semesterRepository.findById(first)).isPresent();
    }

    @Test
    @DisplayName("떠나는 학기가 개강일도 없는 빈 학기면 지운다")
    void deleteEmptyDraftWhenLeaving() throws Exception {
        // given: "다음 학기 시작"을 눌러 만든 빈 학기에 있다가 원래 학기로 돌아가는 경우
        User me = signUp("sub-1", "me@gmail.com");
        Long draft = currentSemesterOf(me);
        Long previous = addSemester(me, LocalDate.of(2026, 3, 2));

        // when
        call(post("/semesters/{id}/switch", previous), me).andExpect(status().isNoContent());

        // then
        flushAndClear();
        assertThat(currentSemesterOf(me)).isEqualTo(previous);
        assertThat(semesterRepository.findById(draft)).isEmpty();
    }

    @Test
    @DisplayName("지금 학기로 다시 바꾸면 아무것도 지우지 않는다")
    void switchToSameSemester() throws Exception {
        // given: 지금 학기가 빈 학기여도
        User me = signUp("sub-1", "me@gmail.com");
        Long draft = currentSemesterOf(me);

        // when
        call(post("/semesters/{id}/switch", draft), me).andExpect(status().isNoContent());

        // then
        flushAndClear();
        assertThat(currentSemesterOf(me)).isEqualTo(draft);
        assertThat(semesterRepository.findById(draft)).isPresent();
    }

    @Test
    @DisplayName("남의 학기로 바꾸려 하면 404 이고 내 지금 학기와 남의 학기는 그대로다")
    void cannotSwitchToOthersSemester() throws Exception {
        // given
        User me = signUp("sub-1", "me@gmail.com");
        User other = signUp("sub-2", "other@gmail.com");
        Long mine = currentSemesterOf(me);
        Long others = currentSemesterOf(other);

        // when & then
        call(post("/semesters/{id}/switch", others), me)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));

        flushAndClear();
        assertThat(currentSemesterOf(me)).isEqualTo(mine);
        assertThat(semesterRepository.findById(mine)).isPresent(); // 빈 학기지만 전환이 실패했으니 지우지 않는다
        assertThat(semesterRepository.findById(others)).isPresent();
    }

    @Test
    @DisplayName("없는 학기로 바꾸려 하면 404")
    void cannotSwitchToMissingSemester() throws Exception {
        User me = signUp("sub-1", "me@gmail.com");

        call(post("/semesters/{id}/switch", 999_999L), me)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
    }

    // ── POST /semesters ──────────────────────────────────

    @Test
    @DisplayName("다음 학기를 시작하면 201 이고, 설정을 이어 쓰되 개강일은 빈 새 학기가 지금 학기가 된다")
    void startNextSemester() throws Exception {
        // given: 설정을 마친 학기
        User me = signUp("sub-1", "me@gmail.com");
        Long first = currentSemesterOf(me);
        semesterRepository.findById(first).orElseThrow()
                .changeSettings(LocalDate.of(2026, 9, 1), 7, 14, StudyStyle.CRAM, new DailyHours(1, 2, 3, 4, 5, 6, 0));
        flushAndClear();

        // when
        ResultActions result = call(post("/semesters"), me);

        // then
        flushAndClear();
        Long next = currentSemesterOf(me);
        assertThat(next).isNotEqualTo(first);
        assertThat(semesterRepository.findById(first)).isPresent();
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(next))
                .andExpect(jsonPath("$.current").value(true))
                .andExpect(jsonPath("$.semesterStart").doesNotExist())
                .andExpect(jsonPath("$.midtermWeek").value(7))
                .andExpect(jsonPath("$.finalWeek").value(14))
                .andExpect(jsonPath("$.studyStyle").value("cram"))
                .andExpect(jsonPath("$.monHours").value(1))
                .andExpect(jsonPath("$.tueHours").value(2))
                .andExpect(jsonPath("$.wedHours").value(3))
                .andExpect(jsonPath("$.thuHours").value(4))
                .andExpect(jsonPath("$.friHours").value(5))
                .andExpect(jsonPath("$.satHours").value(6))
                .andExpect(jsonPath("$.sunHours").value(0));
    }

    @Test
    @DisplayName("개강일이 없어도 계획이 있는 학기는 다음 학기를 시작할 때 지우지 않는다")
    void startNextKeepsDraftWithPlans() throws Exception {
        // given
        User me = signUp("sub-1", "me@gmail.com");
        Long draft = currentSemesterOf(me);
        call(post("/plans").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"수학","type":"class","credits":3,"startWeek":1,"endWeek":8,
                 "hoursPerWeek":3.5,"priority":"high","studyDays":[0,6],"examOnly":"final"}
                """), me).andExpect(status().isCreated());

        // when
        call(post("/semesters"), me).andExpect(status().isCreated());

        // then
        flushAndClear();
        assertThat(currentSemesterOf(me)).isNotEqualTo(draft);
        assertThat(semesterRepository.findById(draft)).isPresent();
    }

    @Test
    @DisplayName("다음 학기를 시작해도 다른 사용자의 학기는 그대로다")
    void startNextDoesNotAffectOthers() throws Exception {
        // given
        User me = signUp("sub-1", "me@gmail.com");
        User other = signUp("sub-2", "other@gmail.com");
        Long others = currentSemesterOf(other);

        // when
        call(post("/semesters"), me).andExpect(status().isCreated());

        // then
        flushAndClear();
        assertThat(currentSemesterOf(other)).isEqualTo(others);
        assertThat(semesterRepository.findAllByUserIdInDisplayOrder(other.getId()))
                .extracting(Semester::getId).containsExactly(others);
    }

    @Test
    @DisplayName("지금 학기가 없으면 다음 학기 시작은 404 SEMESTER_NOT_FOUND")
    void startNextWithoutCurrentSemester() throws Exception {
        // given: 프로필만 있고 첫 학기는 없는 사용자
        User me = userRepository.save(User.ofGoogle("sub-1", "me@gmail.com"));
        profileRepository.save(Profile.createFor(me));

        // when & then
        call(post("/semesters"), me)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SEMESTER_NOT_FOUND"));
        assertThat(semesterRepository.existsByUserId(me.getId())).isFalse();
    }

    @Test
    @DisplayName("토큰 없이 다음 학기를 시작하면 401")
    void startNextWithoutToken() throws Exception {
        mockMvc.perform(post("/semesters")).andExpect(status().isUnauthorized());
    }

    // ── 도우미 ───────────────────────────────────────────

    /** A 의 가입 처리와 같은 순서: 사용자 → 프로필 → 첫 학기 → 지금 학기 지정. */
    private User signUp(String sub, String email) {
        User user = userRepository.save(User.ofGoogle(sub, email));
        Profile profile = profileRepository.save(Profile.createFor(user));
        profile.changeCurrentSemester(semesterService.createFirstSemester(user.getId()));
        return user;
    }

    /** 학기를 하나 더 만든다(지금 학기는 그대로). 개강일 설정 API 가 아직 없어서 SQL 로 개강일을 넣는다. */
    private Long addSemester(User user, LocalDate start) {
        Long id = semesterRepository.save(Semester.empty(user.getId())).getId();
        setStartDate(id, start);
        return id;
    }

    private void setStartDate(Long semesterId, LocalDate start) {
        entityManager.flush();
        entityManager.createNativeQuery("UPDATE semesters SET semester_start = :start WHERE id = :id")
                .setParameter("start", start)
                .setParameter("id", semesterId)
                .executeUpdate();
        entityManager.clear(); // JPA 가 기억하던 (개강일 없는) 학기를 버리고 DB 값을 다시 읽게 한다
    }

    private Long currentSemesterOf(User user) {
        return profileRepository.findByUserId(user.getId()).orElseThrow().getCurrentSemesterId();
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
