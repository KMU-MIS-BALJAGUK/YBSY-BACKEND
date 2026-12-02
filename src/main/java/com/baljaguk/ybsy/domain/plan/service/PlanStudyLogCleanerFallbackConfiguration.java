package com.baljaguk.ybsy.domain.plan.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PlanStudyLogCleanerFallbackConfiguration {

    @Bean
    @ConditionalOnMissingBean(PlanStudyLogCleaner.class)
    PlanStudyLogCleaner noStudyLogCleanerUntilDomainExists() {
        // TODO: Add an adapter that delegates to StudyLogService when that domain is implemented.
        return (planId, userId, semesterId) -> {
        };
    }
}
