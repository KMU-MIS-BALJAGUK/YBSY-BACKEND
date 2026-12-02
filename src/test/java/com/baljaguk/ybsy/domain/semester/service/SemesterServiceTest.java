package com.baljaguk.ybsy.domain.semester.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 첫 학기 생성(원본 create_first_semester). 테스트마다 트랜잭션이 끝나면 롤백돼 서로 데이터를 공유하지 않는다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SemesterServiceTest {

    @Autowired
    private SemesterService semesterService;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Autowired
    private EntityManager em;

    @Test
    @DisplayName("첫 학기는 개강일·요일별 시간이 비어 있고, 시험 주차는 8·15, 공부 성향은 꾸준형이다")
    void firstSemesterIsEmpty() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));

        // when
        Long semesterId = semesterService.createFirstSemester(user.getId());

        // then: 영속성 컨텍스트를 비우고 DB 에서 다시 읽어 실제 저장된 값을 확인한다
        em.flush();
        em.clear();
        Semester semester = semesterRepository.findById(semesterId).orElseThrow();
        assertThat(semester.getUserId()).isEqualTo(user.getId());
        assertThat(semester.getMidtermWeek()).isEqualTo(8);
        assertThat(semester.getFinalWeek()).isEqualTo(15);
        assertThat(semester.getSemesterStart()).isNull();
        assertThat(semester.getStudyStyle()).isEqualTo(StudyStyle.STEADY);
        assertThat(semester.getMonHours()).isNull();
        assertThat(semester.getSunHours()).isNull();
    }

    @Test
    @DisplayName("이미 학기가 있으면 다시 부를 때 IllegalStateException 이고 학기 수가 늘지 않는다")
    void rejectSecondCall() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        semesterService.createFirstSemester(user.getId());

        // when & then
        assertThatThrownBy(() -> semesterService.createFirstSemester(user.getId()))
                .isInstanceOf(IllegalStateException.class);
        assertThat(semesterRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("돌려받은 id 를 현재 학기로 지정하면 다시 읽어도 유지된다")
    void setCurrentSemester() {
        // given: A 의 가입 처리 순서 그대로 (사용자 → 프로필 → 첫 학기 → 현재 학기 지정)
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        Profile profile = profileRepository.save(Profile.createFor(user));

        // when
        Long semesterId = semesterService.createFirstSemester(user.getId());
        profile.changeCurrentSemester(semesterId);
        em.flush(); // 변경 감지로 UPDATE profiles 가 나간다
        em.clear();

        // then
        Profile reloaded = profileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(reloaded.getCurrentSemesterId()).isEqualTo(semesterId);
    }

    @Test
    @DisplayName("사용자를 지우면 그 사용자의 학기도 지워진다 (ON DELETE CASCADE)")
    void cascadeOnUserDelete() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        Long semesterId = semesterService.createFirstSemester(user.getId());
        em.flush(); // 네이티브 SQL 은 영속성 컨텍스트를 거치지 않으므로 먼저 DB 에 반영한다

        // when: JPA 가 아니라 DB 의 FK 규칙을 확인하려고 네이티브 SQL 로 지운다
        em.createNativeQuery("DELETE FROM users WHERE id = :id")
                .setParameter("id", user.getId())
                .executeUpdate();
        em.clear();

        // then
        assertThat(semesterRepository.findById(semesterId)).isEmpty();
    }
}
