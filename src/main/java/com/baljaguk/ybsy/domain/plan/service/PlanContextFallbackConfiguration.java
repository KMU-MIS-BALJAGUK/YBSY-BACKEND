package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlanContextFallbackConfiguration {

    @Bean
    @ConditionalOnMissingBean(PlanContextProvider.class)
    PlanContextProvider unavailablePlanContextProvider() {
        // TODO: Replace with an adapter to the authenticated-user and current-semester services.
        // Its creation lookup must lock the semester row until PlanService commits.
        return new PlanContextProvider() {
            @Override
            public PlanContext getCurrentContext() {
                throw new BusinessException(ErrorCode.PLAN_CONTEXT_UNAVAILABLE);
            }

            @Override
            public PlanContext getCurrentContextForPlanCreation() {
                throw new BusinessException(ErrorCode.PLAN_CONTEXT_UNAVAILABLE);
            }
        };
    }
}
