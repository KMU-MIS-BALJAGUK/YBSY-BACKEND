package com.baljaguk.ybsy.domain.category.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baljaguk.ybsy.domain.category.dto.PlanCategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.PlanCategoryResponse;
import com.baljaguk.ybsy.domain.category.entity.PlanCategory;
import com.baljaguk.ybsy.domain.category.repository.PlanCategoryRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.baljaguk.ybsy.global.security.CurrentUserIdProvider;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlanCategoryServiceTest {

    @Mock
    private PlanCategoryRepository categoryRepository;

    @Mock
    private CurrentUserIdProvider currentUserIdProvider;

    @InjectMocks
    private PlanCategoryService categoryService;

    @BeforeEach
    void setUp() {
        lenient().when(currentUserIdProvider.getCurrentUserId()).thenReturn(7L);
        lenient().when(currentUserIdProvider.getCurrentUserIdForUpdate()).thenReturn(7L);
    }

    @Test
    @DisplayName("현재 사용자 계정의 내 유형 목록을 학기 구분 없이 조회한다")
    void listsCategoriesForCurrentAccount() {
        when(categoryRepository.findAllByUserIdOrderByIdAsc(7L)).thenReturn(List.of());

        assertThat(categoryService.getCategories()).isEmpty();

        verify(categoryRepository).findAllByUserIdOrderByIdAsc(7L);
    }

    @Test
    @DisplayName("사용자별 10개 제한 안에서 내 유형을 추가한다")
    void createsCategoryForCurrentAccount() {
        when(categoryRepository.countByUserId(7L)).thenReturn(2L);
        when(categoryRepository.existsByUserIdAndName(7L, "운동")).thenReturn(false);
        when(categoryRepository.save(any(PlanCategory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PlanCategoryResponse response = categoryService.createCategory(new PlanCategoryCreateRequest("운동"));

        assertThat(response.name()).isEqualTo("운동");
        verify(categoryRepository).save(any(PlanCategory.class));
    }

    @Test
    @DisplayName("내 유형이 10개면 추가를 거절한다")
    void rejectsCategoryWhenLimitReached() {
        when(categoryRepository.countByUserId(7L)).thenReturn(10L);

        assertThatThrownBy(() -> categoryService.createCategory(new PlanCategoryCreateRequest("운동")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.CATEGORY_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("같은 사용자에게 이미 있는 이름은 추가할 수 없다")
    void rejectsDuplicateCategoryName() {
        when(categoryRepository.countByUserId(7L)).thenReturn(1L);
        when(categoryRepository.existsByUserIdAndName(7L, "운동")).thenReturn(true);

        assertThatThrownBy(() -> categoryService.createCategory(new PlanCategoryCreateRequest("운동")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.CATEGORY_NAME_DUPLICATED);
    }

    @Test
    @DisplayName("본인 소유의 내 유형만 삭제한다")
    void deletesOwnedCategory() {
        PlanCategory category = PlanCategory.create(7L, "운동");
        when(categoryRepository.findByIdAndUserId(31L, 7L)).thenReturn(Optional.of(category));

        categoryService.deleteCategory(31L);

        verify(categoryRepository).delete(category);
    }

    @Test
    @DisplayName("다른 사용자의 내 유형은 존재 여부를 드러내지 않고 404를 반환한다")
    void doesNotDeleteAnotherUsersCategory() {
        when(categoryRepository.findByIdAndUserId(31L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> categoryService.deleteCategory(31L))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }
}
