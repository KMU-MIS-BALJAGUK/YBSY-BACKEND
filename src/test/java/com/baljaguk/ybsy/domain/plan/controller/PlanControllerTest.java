package com.baljaguk.ybsy.domain.plan.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PlanController.class)
@AutoConfigureMockMvc(addFilters = false)
class PlanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlanService planService;

    @Test
    @DisplayName("현재 학기 계획 목록을 DTO 배열로 반환한다")
    void returnsPlanList() throws Exception {
        when(planService.getPlans()).thenReturn(List.of(response()));

        mockMvc.perform(get("/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("자료구조"))
                .andExpect(jsonPath("$[0].startWeek").value(1));
    }

    @Test
    @DisplayName("계획 단건을 조회하고 다른 사용자의 계획은 404 응답을 반환한다")
    void getsSinglePlanAndReturnsNotFoundWhenUnavailable() throws Exception {
        when(planService.getPlan(15L)).thenReturn(response());
        when(planService.getPlan(99L)).thenThrow(new BusinessException(ErrorCode.NOT_FOUND));

        mockMvc.perform(get("/plans/15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(15));
        mockMvc.perform(get("/plans/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    @DisplayName("유효한 계획 추가 요청에 201과 DTO를 반환한다")
    void createsPlan() throws Exception {
        when(planService.createPlan(any(PlanCreateRequest.class))).thenReturn(response());

        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "자료구조",
                                  "type": "CLASS",
                                  "credits": 3,
                                  "loadLevel": "NORMAL",
                                  "startWeek": 1,
                                  "endWeek": 16,
                                  "hoursPerWeek": 4.5,
                                  "priority": "IMPORTANT",
                                  "noExam": false,
                                  "examOnly": false,
                                  "studyDays": [1, 3]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("자료구조"));
    }

    @Test
    @DisplayName("여러 계획을 추가하면 201과 응답 배열을 반환한다")
    void createsPlansInBulk() throws Exception {
        when(planService.createPlans(any(PlanBulkCreateRequest.class))).thenReturn(List.of(response()));

        mockMvc.perform(post("/plans/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "plans": [
                                    {
                                      "title": "자료구조",
                                      "type": "CLASS",
                                      "credits": 3,
                                      "loadLevel": "NORMAL",
                                      "startWeek": 1,
                                      "endWeek": 16,
                                      "hoursPerWeek": 4.5,
                                      "priority": "IMPORTANT"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].title").value("자료구조"));
    }

    @Test
    @DisplayName("계획을 수정하고 중단 상태를 전환한다")
    void updatesStopsAndRestartsPlan() throws Exception {
        when(planService.updatePlan(anyLong(), any(PlanUpdateRequest.class))).thenReturn(response());
        when(planService.stopPlan(15L)).thenReturn(response());
        when(planService.restartPlan(15L)).thenReturn(response());

        mockMvc.perform(patch("/plans/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"자료구조\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("자료구조"));
        mockMvc.perform(post("/plans/15/stop")).andExpect(status().isOk());
        mockMvc.perform(post("/plans/15/restart")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("수정 요청의 잘못된 주당 시간은 입력 오류로 응답한다")
    void rejectsInvalidPatchHours() throws Exception {
        mockMvc.perform(patch("/plans/15")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hoursPerWeek\":4.2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("계획 삭제는 204 응답을 반환한다")
    void deletesPlan() throws Exception {
        mockMvc.perform(delete("/plans/15")).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("0.5 단위가 아닌 주당 시간은 입력 오류로 응답한다")
    void rejectsInvalidHours() throws Exception {
        mockMvc.perform(post("/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "자료구조",
                                  "type": "CLASS",
                                  "credits": 3,
                                  "loadLevel": "NORMAL",
                                  "startWeek": 1,
                                  "endWeek": 16,
                                  "hoursPerWeek": 4.2,
                                  "priority": "IMPORTANT"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    private PlanResponse response() {
        return new PlanResponse(
                15L, "자료구조", PlanType.CLASS, 3, PlanLoadLevel.NORMAL,
                1, 16, null, null, new BigDecimal("4.5"), PlanPriority.IMPORTANT,
                null, false, false, List.of(1, 3), null);
    }
}
