package com.baljaguk.ybsy.domain.category.service;

import com.baljaguk.ybsy.domain.category.dto.PlanCategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.PlanCategoryResponse;
import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import com.baljaguk.ybsy.domain.category.repository.PlanCategoryRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.baljaguk.ybsy.global.security.CurrentUserIdProvider;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanCategoryService {

    private static final long MAX_CATEGORIES_PER_USER = 10;

    private final PlanCategoryRepository categoryRepository;
    private final CurrentUserIdProvider currentUserIdProvider;

    public PlanCategoryService(
            PlanCategoryRepository categoryRepository,
            CurrentUserIdProvider currentUserIdProvider) {
        this.categoryRepository = categoryRepository;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @Transactional(readOnly = true)
    public List<PlanCategoryResponse> getCategories() {
        long userId = currentUserIdProvider.getCurrentUserId();
        return categoryRepository.findAllByUserIdOrderByIdAsc(userId).stream()
                .map(PlanCategoryResponse::from)
                .toList();
    }

    @Transactional
    public PlanCategoryResponse createCategory(PlanCategoryCreateRequest request) {
        long userId = currentUserIdProvider.getCurrentUserIdForUpdate();
        if (categoryRepository.countByUserId(userId) >= MAX_CATEGORIES_PER_USER) {
            throw new BusinessException(ErrorCode.CATEGORY_LIMIT_EXCEEDED);
        }
        if (categoryRepository.existsByUserIdAndName(userId, request.name())) {
            throw new BusinessException(ErrorCode.CATEGORY_NAME_DUPLICATED);
        }
        PlanCategory category = categoryRepository.save(PlanCategory.create(userId, request.name()));
        return PlanCategoryResponse.from(category);
    }

    @Transactional
    public void deleteCategory(long categoryId) {
        long userId = currentUserIdProvider.getCurrentUserId();
        PlanCategory category = categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        // The plan_categories FK uses ON DELETE SET NULL, so affected plans remain as “기타”.
        categoryRepository.delete(category);
    }
}
