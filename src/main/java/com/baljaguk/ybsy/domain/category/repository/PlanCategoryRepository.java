package com.baljaguk.ybsy.domain.category.repository;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanCategoryRepository extends JpaRepository<PlanCategory, Long> {

    List<PlanCategory> findAllByUserIdOrderByIdAsc(long userId);

    long countByUserId(long userId);

    boolean existsByUserIdAndName(long userId, String name);

    Optional<PlanCategory> findByIdAndUserId(long id, long userId);
}
