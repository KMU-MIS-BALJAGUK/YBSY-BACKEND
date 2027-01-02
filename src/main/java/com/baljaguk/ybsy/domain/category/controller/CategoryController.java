package com.baljaguk.ybsy.domain.category.controller;

import com.baljaguk.ybsy.domain.category.dto.CategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.CategoryResponse;
import com.baljaguk.ybsy.domain.category.service.CategoryService;
import com.baljaguk.ybsy.global.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "내 유형", description = "사용자가 직접 만드는 계획 유형. 모든 학기에서 같이 쓴다")
@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "내 유형 목록", description = "만든 순서로 준다.")
    @GetMapping
    public List<CategoryResponse> list(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return categoryService.list(userId);
    }

    @Operation(summary = "내 유형 추가", description = """
            사용자당 10개까지. 만든 뒤 계획을 type=custom, categoryId=이 id 로 저장한다.
            오류: 409 CATEGORY_LIMIT_EXCEEDED(10개 초과) · 409 CATEGORY_NAME_DUPLICATED(같은 이름).""")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Parameter(hidden = true) @CurrentUserId Long userId,
                                   @Valid @RequestBody CategoryCreateRequest request) {
        return categoryService.create(userId, request);
    }

    @Operation(summary = "내 유형 삭제", description = """
            그 유형의 계획은 지워지지 않고 "기타"(type=custom, categoryId=null)로 남는다. 지난 학기의 계획도 같다.
            없거나 남의 유형이면 404 CATEGORY_NOT_FOUND.""")
    @DeleteMapping("/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(hidden = true) @CurrentUserId Long userId, @PathVariable Long categoryId) {
        categoryService.delete(userId, categoryId);
    }
}
