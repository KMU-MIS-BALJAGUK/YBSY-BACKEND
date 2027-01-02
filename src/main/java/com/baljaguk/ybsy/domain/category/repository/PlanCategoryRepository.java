package com.baljaguk.ybsy.domain.category.repository;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanCategoryRepository extends JpaRepository<PlanCategory, Long> {

    /** 만든 순서 (id 는 만들 때마다 커진다). */
    List<PlanCategory> findAllByUserIdOrderByIdAsc(Long userId);

    Optional<PlanCategory> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndName(Long userId, String name);

    long countByUserId(Long userId);
}
