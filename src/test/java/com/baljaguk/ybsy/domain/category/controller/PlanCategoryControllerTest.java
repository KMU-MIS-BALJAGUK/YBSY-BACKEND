package com.baljaguk.ybsy.domain.category.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.category.dto.PlanCategoryCreateRequest;
import com.baljaguk.ybsy.domain.category.dto.PlanCategoryResponse;
import com.baljaguk.ybsy.domain.category.service.PlanCategoryService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PlanCategoryController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlanCategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlanCategoryService categoryService;

    @Test
    @DisplayName("내 유형 목록을 응답 배열로 반환한다")
    void getsCategories() throws Exception {
        when(categoryService.getCategories()).thenReturn(List.of(new PlanCategoryResponse(3L, "운동", null)));

        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3))
                .andExpect(jsonPath("$[0].name").value("운동"));
    }

    @Test
    @DisplayName("유효한 이름을 추가하면 201과 응답 DTO를 반환한다")
    void createsCategory() throws Exception {
        when(categoryService.createCategory(any(PlanCategoryCreateRequest.class)))
                .thenReturn(new PlanCategoryResponse(3L, "운동", null));

        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"운동\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("운동"));
    }

    @Test
    @DisplayName("이름이 10자를 넘으면 입력 오류를 반환한다")
    void rejectsLongName() throws Exception {
        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"가나다라마바사아자차카\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("사용자별 제한 오류 코드를 응답한다")
    void returnsCategoryLimitCode() throws Exception {
        when(categoryService.createCategory(any(PlanCategoryCreateRequest.class)))
                .thenThrow(new BusinessException(ErrorCode.CATEGORY_LIMIT_EXCEEDED));

        mockMvc.perform(post("/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"운동\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_LIMIT_EXCEEDED"));
    }

    @Test
    @DisplayName("내 유형을 삭제하면 204를 반환한다")
    void deletesCategory() throws Exception {
        mockMvc.perform(delete("/categories/3")).andExpect(status().isNoContent());
    }
}
