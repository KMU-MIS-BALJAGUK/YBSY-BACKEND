package com.baljaguk.ybsy.domain.semester.repository;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SemesterRepository extends JpaRepository<Semester, Long> {

    /** 첫 학기 생성: 이 사용자에게 학기가 하나라도 있는지. 있으면 첫 로그인이 아니다. */
    boolean existsByUserId(Long userId);
}
