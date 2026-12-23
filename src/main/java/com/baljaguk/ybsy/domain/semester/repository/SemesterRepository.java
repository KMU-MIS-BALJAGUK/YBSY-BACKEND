package com.baljaguk.ybsy.domain.semester.repository;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    /** 계획 등록과 학기 전환에서 같은 학기의 개수 검사와 빈 학기 삭제를 직렬화한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Semester> findLockedByIdAndUserId(Long id, Long userId);

    /** 첫 학기 생성: 이 사용자에게 학기가 하나라도 있는지. 있으면 첫 로그인이 아니다. */
    boolean existsByUserId(Long userId);

    /** 학기 전환: 내 학기만 찾는다. 남의 학기 id 면 비어 있다 (원본 RLS "semesters: select own"). */
    Optional<Semester> findByIdAndUserId(Long id, Long userId);

    /**
     * 학기 목록 (원본 semesters.ts 와 같은 순서): 개강일 순, 개강일 없는(설정 중인) 학기는 맨 뒤, 같으면 만든 순.
     * MySQL 은 오름차순에서 NULL 을 맨 앞에 두므로, CASE 로 "개강일 없음"을 1로 만들어 먼저 정렬해 맨 뒤로 보낸다.
     * 마지막의 id 는 생성 시각까지 같을 때도 순서가 항상 같도록 넣었다.
     */
    @Query("""
            SELECT s FROM Semester s
             WHERE s.userId = :userId
             ORDER BY CASE WHEN s.semesterStart IS NULL THEN 1 ELSE 0 END,
                      s.semesterStart, s.createdAt, s.id
            """)
    List<Semester> findAllByUserIdInDisplayOrder(@Param("userId") Long userId);
}
