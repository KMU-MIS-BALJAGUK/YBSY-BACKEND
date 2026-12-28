package com.baljaguk.ybsy.domain.certificate.repository;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    long countByOwnerId(Long ownerId);
    java.util.Optional<Certificate> findFirstByOwnerIdAndNameAndExamDateOrderByIdAsc(Long ownerId, String name, java.time.LocalDate examDate);
    boolean existsByOwnerIdAndNameAndRound(Long ownerId, String name, String round);
    java.util.Optional<Certificate> findByIdAndOwnerId(Long id, Long ownerId);

    // 동일 공용 회차는 접수 기간 확인, 시험일 확인 순으로 우선한다. 같으면 정식명을 반환한다.
    // 개인 회차와 기존 공용 ID는 보존한다.
    @Query("""
            SELECT c FROM Certificate c
             WHERE (c.ownerId IS NULL OR c.ownerId = :userId)
               AND NOT (c.ownerId IS NULL AND c.name = '정보처리기사'
                   AND c.round = '2027년 정기 1회 필기 (예정)'
                   AND EXISTS (SELECT 1 FROM Certificate other
                       WHERE other.ownerId IS NULL AND other.name = c.name
                         AND other.round = '2027년 정기 1회 필기'
                         AND (CASE WHEN (other.registrationVerified = true OR other.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED) THEN 2 ELSE 0 END + CASE WHEN other.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED THEN 1 ELSE 0 END) >= (CASE WHEN (c.registrationVerified = true OR c.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED) THEN 2 ELSE 0 END + CASE WHEN c.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED THEN 1 ELSE 0 END)))
               AND NOT (c.ownerId IS NULL AND c.name = '정보처리기사'
                   AND c.round = '2027년 정기 1회 필기'
                   AND EXISTS (SELECT 1 FROM Certificate other
                       WHERE other.ownerId IS NULL AND other.name = c.name
                         AND other.round = '2027년 정기 1회 필기 (예정)'
                         AND (CASE WHEN (other.registrationVerified = true OR other.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED) THEN 2 ELSE 0 END + CASE WHEN other.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED THEN 1 ELSE 0 END) > (CASE WHEN (c.registrationVerified = true OR c.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED) THEN 2 ELSE 0 END + CASE WHEN c.scheduleStatus = com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus.VERIFIED THEN 1 ELSE 0 END)))
               AND (:keyword = '' OR LOCATE(LOWER(:keyword), LOWER(c.name)) > 0)
             ORDER BY c.name, c.examDate, c.id
            """)
    List<Certificate> searchVisible(@Param("userId") Long userId, @Param("keyword") String keyword);
}
