package com.baljaguk.ybsy.domain.plan.repository;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, Long> {

    List<Plan> findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(Long userId, Long semesterId);

    Optional<Plan> findByIdAndUserIdAndSemesterId(Long id, Long userId, Long semesterId);

    boolean existsByUserIdAndSemesterIdAndTitleAndIdNot(Long userId, Long semesterId, String title, Long id);

    boolean existsByUserIdAndSemesterId(Long userId, Long semesterId);

    boolean existsByUserIdAndSemesterIdAndTitle(Long userId, Long semesterId, String title);

    long countByUserIdAndSemesterId(Long userId, Long semesterId);
}
