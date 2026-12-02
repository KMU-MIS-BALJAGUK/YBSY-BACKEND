package com.baljaguk.ybsy.domain.category.controller;

import com.baljaguk.ybsy.domain.category.dto.PlanCategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.PlanCategoryResponse;
import com.baljaguk.ybsy.domain.category.service.PlanCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Plan categories", description = "사용자 계정별 계획 유형 관리")
@RestController
@RequestMapping("/categories")
public class PlanCategoryController {

    private final PlanCategoryService categoryService;

    public PlanCategoryController(PlanCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "내 유형 목록 조회")
    @GetMapping
    public List<PlanCategoryResponse> getCategories() {
        return categoryService.getCategories();
    }

    @Operation(summary = "내 유형 추가")
    @PostMapping
    public ResponseEntity<PlanCategoryResponse> createCategory(
            @Valid @RequestBody PlanCategoryCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(request));
    }

    @Operation(summary = "내 유형 삭제")
    @DeleteMapping("/{categoryId}")
    public ResponseEntity<Void> deleteCategory(@PathVariable long categoryId) {
        categoryService.deleteCategory(categoryId);
        return ResponseEntity.noContent().build();
    }
}
