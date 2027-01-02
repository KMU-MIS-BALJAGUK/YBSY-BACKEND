package com.baljaguk.ybsy.domain.category.service;

import com.baljaguk.ybsy.domain.category.dto.CategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.CategoryResponse;
import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import com.baljaguk.ybsy.domain.category.repository.PlanCategoryRepository;
import com.baljaguk.ybsy.domain.user.service.CurrentSemesterService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 유형 (원본 plan_categories, enforce_category_limit).
 *
 * <p>추가와 삭제는 먼저 프로필 행을 잠근다. 계획 등록·수정도 같은 행부터 잠그므로 한 사용자의 작업이 차례로 처리된다.
 * 그래서 동시에 추가해도 10개를 넘지 않고, 계획에 연결하는 도중에 그 유형이 지워지지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    public static final int MAX_CATEGORIES = 10;

    private final PlanCategoryRepository categoryRepository;
    private final CurrentSemesterService currentSemesterService;

    public List<CategoryResponse> list(Long userId) {
        return categoryRepository.findAllByUserIdOrderByIdAsc(userId).stream().map(CategoryResponse::from).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoryResponse create(Long userId, CategoryCreateRequest request) {
        lockUser(userId);
        if (categoryRepository.existsByUserIdAndName(userId, request.name())) {
            throw new BusinessException(ErrorCode.CATEGORY_NAME_DUPLICATED);
        }
        if (categoryRepository.countByUserId(userId) >= MAX_CATEGORIES) {
            throw new BusinessException(ErrorCode.CATEGORY_LIMIT_EXCEEDED);
        }
        return CategoryResponse.from(categoryRepository.save(PlanCategory.create(userId, request.name())));
    }

    /** 그 유형의 계획은 지워지지 않고 "기타"로 남는다 (DB 의 ON DELETE SET NULL). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long userId, Long categoryId) {
        lockUser(userId);
        categoryRepository.delete(categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_FOUND)));
    }

    /**
     * 계획에 연결하기 전에 내 유형인지 확인한다. <b>호출 계약 (C: 계획)</b>: 프로필 행을 잠근 트랜잭션 안에서 부른다
     * ({@code SemesterService.lockCurrentForPlans} 가 잠근다). 그래야 확인한 뒤 저장하기 전에 유형이 지워지지 않는다.
     *
     * @throws BusinessException CATEGORY_NOT_FOUND 없거나 다른 사용자의 유형
     */
    public void requireOwned(Long userId, Long categoryId) {
        if (!categoryRepository.existsByIdAndUserId(categoryId, userId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
    }

    /** 지금 학기 id 는 쓰지 않는다. 프로필 행을 잠그는 공통 메서드라서 부른다. */
    private void lockUser(Long userId) {
        currentSemesterService.getForUpdate(userId);
    }
}
