package com.baljaguk.ybsy.domain.plan.repository;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, Long> {

    List<Plan> findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(Long userId, Long semesterId);

    boolean existsByUserIdAndSemesterId(Long userId, Long semesterId);

    boolean existsByUserIdAndSemesterIdAndTitle(Long userId, Long semesterId, String title);

    long countByUserIdAndSemesterId(Long userId, Long semesterId);
}
