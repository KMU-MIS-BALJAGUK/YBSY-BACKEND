package com.baljaguk.ybsy.domain.category.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import com.baljaguk.ybsy.domain.category.repository.PlanCategoryRepository;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class PlanCategoryDeletionPersistenceTest {

    @Autowired
    private PlanCategoryRepository categoryRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("내 유형을 삭제하면 해당 계획은 기타 상태로 남는다")
    void clearsCategoryReferenceWhenCategoryIsDeleted() {
        PlanCategory category = categoryRepository.saveAndFlush(PlanCategory.create(7L, "운동"));
        Plan plan = planRepository.saveAndFlush(Plan.create(
                7L, 12L, "헬스", PlanType.CATEGORY, null, PlanLoadLevel.NORMAL,
                1, 16, null, null, new BigDecimal("4.5"), PlanPriority.NORMAL,
                category.getId(), false, false, null));

        categoryRepository.delete(category);
        entityManager.flush();
        entityManager.clear();

        assertThat(planRepository.findById(plan.getId()).orElseThrow().getCategoryId()).isNull();
    }
}
