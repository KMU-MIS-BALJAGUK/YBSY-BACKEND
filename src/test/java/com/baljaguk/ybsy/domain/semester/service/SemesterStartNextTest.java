package com.baljaguk.ybsy.domain.semester.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.semester.dto.SemesterResponse;
import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** 다음 학기 시작 (POST /semesters, 원본 start_next_semester). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SemesterStartNextTest {

    @Autowired private SemesterService semesterService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ProfileRepository profileRepository;
    @Autowired private EntityManager em;

    /** 가입 처리와 같은 순서로 사용자·프로필·첫 학기를 만들고 지금 학기로 지정한다. */
    private Profile signUp() {
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        Profile profile = profileRepository.save(Profile.createFor(user));
        profile.changeCurrentSemester(semesterService.createFirstSemester(user.getId()));
        return profile;
    }

    @Test
    @DisplayName("설정을 마친 학기에서 시작하면 개강일만 비우고 나머지 설정을 이어 쓴 새 학기가 지금 학기가 된다")
    void copiesSettingsExceptStart() {
        // given
        Profile profile = signUp();
        Long userId = profile.getUser().getId();
        Semester first = semesterRepository.findById(profile.getCurrentSemesterId()).orElseThrow();
        first.changeSettings(LocalDate.of(2026, 3, 2), 7, 14, StudyStyle.CRAM, new DailyHours(1, 2, 3, 4, 5, 6, 0));

        // when
        SemesterResponse next = semesterService.startNextSemester(userId);
        em.flush();
        em.clear();

        // then
        assertThat(next.current()).isTrue();
        assertThat(next.semesterStart()).isNull();
        Semester saved = semesterRepository.findById(next.id()).orElseThrow();
        assertThat(saved.getMidtermWeek()).isEqualTo(7);
        assertThat(saved.getFinalWeek()).isEqualTo(14);
        assertThat(saved.getStudyStyle()).isEqualTo(StudyStyle.CRAM);
        assertThat(saved.getMonHours()).isEqualTo(1);
        assertThat(saved.getSunHours()).isEqualTo(0);
        assertThat(profileRepository.findByUserId(userId).orElseThrow().getCurrentSemesterId()).isEqualTo(next.id());
        assertThat(semesterRepository.findById(first.getId())).isPresent(); // 설정을 마친 학기는 남는다
    }

    @Test
    @DisplayName("빈 학기에서 다시 시작하면 떠나는 빈 학기는 지워져 빈 학기가 쌓이지 않는다")
    void deletesLeavingEmptyDraft() {
        // given: 첫 학기를 설정하지 않은 상태
        Profile profile = signUp();
        Long firstId = profile.getCurrentSemesterId();

        // when
        SemesterResponse next = semesterService.startNextSemester(profile.getUser().getId());
        em.flush();
        em.clear();

        // then
        assertThat(semesterRepository.findById(firstId)).isEmpty();
        assertThat(semesterRepository.findAllByUserIdInDisplayOrder(profile.getUser().getId()))
                .extracting(Semester::getId).containsExactly(next.id());
    }

    @Test
    @DisplayName("지금 학기가 없으면 SEMESTER_NOT_FOUND 이고 학기를 만들지 않는다")
    void noCurrentSemester() {
        // given: 첫 학기를 만들기 전 (프로필만 있음)
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        profileRepository.save(Profile.createFor(user));

        // when & then
        assertThatThrownBy(() -> semesterService.startNextSemester(user.getId()))
                .isInstanceOf(BusinessException.class);
        assertThat(semesterRepository.existsByUserId(user.getId())).isFalse();
    }
}
