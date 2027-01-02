package com.baljaguk.ybsy.domain.studylog.repository;

import com.baljaguk.ybsy.domain.studylog.entity.StudyLog;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudyLogRepository extends JpaRepository<StudyLog, Long> {

    /** 지금 학기 기록을 날짜순으로. from·to 는 각각 생략(null)할 수 있고 양 끝 날짜를 포함한다. */
    @Query("""
            SELECT l FROM StudyLog l
             WHERE l.userId = :userId AND l.semesterId = :semesterId
               AND (CAST(:from AS LocalDate) IS NULL OR l.studyDate >= :from)
               AND (CAST(:to AS LocalDate) IS NULL OR l.studyDate <= :to)
             ORDER BY l.studyDate, l.id
            """)
    List<StudyLog> findAllInPeriod(@Param("userId") Long userId, @Param("semesterId") Long semesterId,
                                   @Param("from") LocalDate from, @Param("to") LocalDate to);

    Optional<StudyLog> findByUserIdAndSemesterIdAndPlanIdAndStudyDate(
            Long userId, Long semesterId, Long planId, LocalDate studyDate);

    Optional<StudyLog> findByUserIdAndSemesterIdAndCertificateIdAndStudyDate(
            Long userId, Long semesterId, Long certificateId, LocalDate studyDate);

    Optional<StudyLog> findByIdAndUserIdAndSemesterId(Long id, Long userId, Long semesterId);

    boolean existsByUserIdAndSemesterId(Long userId, Long semesterId);
}
