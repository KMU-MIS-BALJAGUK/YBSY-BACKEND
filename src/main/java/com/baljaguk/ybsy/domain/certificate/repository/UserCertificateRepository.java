package com.baljaguk.ybsy.domain.certificate.repository;

import com.baljaguk.ybsy.domain.certificate.entity.UserCertificate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserCertificateRepository extends JpaRepository<UserCertificate, Long> {
    @EntityGraph(attributePaths = "certificate")
    List<UserCertificate> findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(Long userId, Long semesterId);
    @EntityGraph(attributePaths = "certificate")
    Optional<UserCertificate> findByUserIdAndSemesterIdAndCertificateId(Long userId, Long semesterId, Long certificateId);
    boolean existsByUserIdAndSemesterIdAndCertificateId(Long userId, Long semesterId, Long certificateId);
    // 이전 예정명과 정식명은 같은 공용 회차이므로 사용자·학기 안에서 함께 검사한다.
    @Query("""
            SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END
              FROM UserCertificate s JOIN s.certificate c
             WHERE s.userId = :userId AND s.semesterId = :semesterId
               AND c.ownerId IS NULL AND c.name = '정보처리기사'
               AND c.round IN ('2027년 정기 1회 필기', '2027년 정기 1회 필기 (예정)')
            """)
    boolean existsEquivalentInformationProcessingRound(@Param("userId") Long userId, @Param("semesterId") Long semesterId);
    boolean existsByUserIdAndSemesterId(Long userId, Long semesterId);
}
