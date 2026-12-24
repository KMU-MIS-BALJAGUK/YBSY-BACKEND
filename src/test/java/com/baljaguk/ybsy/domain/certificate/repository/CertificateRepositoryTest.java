package com.baljaguk.ybsy.domain.certificate.repository;

import static com.baljaguk.ybsy.domain.certificate.CertificateFixture.round;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class)
class CertificateRepositoryTest {
    private static final LocalDate EXAM = LocalDate.of(2026, 5, 1);

    private final String prefix = UUID.randomUUID().toString();

    @Autowired private CertificateRepository certificates;
    @Autowired private UserRepository users;
    @Autowired private EntityManager em;

    private Long user(String key) {
        return users.save(User.ofGoogle(key, key + "@example.com")).getId();
    }

    @Test
    @DisplayName("공용 회차 이름을 대소문자 구분 없이 부분 검색하고 이름과 시험일 순으로 정렬한다")
    void sorted() {
        Long me = user("me");
        var last = certificates.save(round(prefix + "SQLP", "1회", EXAM, null));
        var second = certificates.save(round(prefix + "SQLD", "2회", EXAM.plusDays(1), null));
        var first = certificates.save(round(prefix + "SQLD", "1회", EXAM, null));
        certificates.save(round(prefix + "ADsP", "1회", EXAM, null));

        assertThat(certificates.searchVisible(me, prefix + "sql")).extracting(Certificate::getId)
                .containsExactly(first.getId(), second.getId(), last.getId());
    }

    @Test
    @DisplayName("이름과 시험일이 같으면 회차 문자열과 무관하게 ID 오름차순으로 반환한다")
    void sameDate() {
        Long me = user("me");
        var first = certificates.save(round(prefix, "2회", EXAM, null));
        var second = certificates.save(round(prefix, "1회", EXAM, me));

        assertThat(certificates.searchVisible(me, prefix)).extracting(Certificate::getId)
                .containsExactly(first.getId(), second.getId());
    }

    @ParameterizedTest
    @ValueSource(strings = {"%", "_"})
    @DisplayName("퍼센트와 밑줄을 와일드카드가 아닌 실제 문자로 검색한다")
    void literal(String keyword) {
        Long me = user("me");
        certificates.save(round(prefix + "A", "1회", EXAM, null));
        certificates.save(round(prefix + keyword, "1회", EXAM, me));

        assertThat(certificates.searchVisible(me, prefix + keyword)).extracting(Certificate::getName)
                .containsExactly(prefix + keyword);
    }

    @Test
    @DisplayName("공용 회차의 이름과 회차가 같으면 시험일이 달라도 중복을 막는다")
    void publicDuplicate() {
        certificates.saveAndFlush(round(prefix + "SQLD", "1회", EXAM, null));
        assertThatThrownBy(() -> certificates.saveAndFlush(round(prefix + "SQLD", "1회", EXAM.plusDays(1), null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("한 사용자 안에서 같은 이름과 회차를 중복 등록할 수 없다")
    void privateDuplicate() {
        Long me = user("me");
        certificates.saveAndFlush(round(prefix + "SQLD", "1회", EXAM, me));
        assertThatThrownBy(() -> certificates.saveAndFlush(round(prefix + "SQLD", "1회", EXAM, me)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("공용과 각 사용자는 같은 이름과 회차를 가질 수 있고 탈퇴하면 본인 회차만 사라진다")
    void cascade() {
        Long me = user("me");
        Long other = user("other");
        var shared = certificates.save(round(prefix, "1회", EXAM, null));
        var mine = certificates.save(round(prefix, "1회", EXAM, me));
        var theirs = certificates.save(round(prefix, "1회", EXAM, other));

        users.deleteById(me);
        em.flush();
        em.clear();

        assertThat(certificates.existsById(mine.getId())).isFalse();
        assertThat(certificates.searchVisible(other, prefix)).extracting(Certificate::getId)
                .containsExactlyInAnyOrder(shared.getId(), theirs.getId());
    }

    @Test
    @DisplayName("기사 회차는 공식 시험 기간 시작일과 종료일을 함께 반환한다")
    void seededExamPeriod() {
        Long me = user("period-check");
        var result = certificates.searchVisible(me, "정보처리기사");
        assertThat(result).filteredOn(c -> c.getRound().equals("2026년 정기 3회 필기"))
                .singleElement().satisfies(c -> {
                    assertThat(c.getExamDate()).isEqualTo(LocalDate.of(2026, 8, 7));
                    assertThat(c.getExamEndDate()).isEqualTo(LocalDate.of(2026, 9, 1));
                });
    }

    @Test
    @DisplayName("엔티티를 우회해도 접수 마감일이 시험일과 같으면 DB에서 거절한다")
    void dates() {
        var saved = certificates.saveAndFlush(round(prefix + "SQLD", "1회", EXAM, null));
        assertThatThrownBy(() -> em.createNativeQuery("UPDATE certificates SET apply_end = exam_date WHERE id = :id")
                .setParameter("id", saved.getId()).executeUpdate()).isInstanceOf(PersistenceException.class);
    }
}
