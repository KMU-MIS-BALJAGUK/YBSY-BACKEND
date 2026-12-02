package com.baljaguk.ybsy.domain.plan.service;

/**
 * Integration boundary for the not-yet-implemented authentication and semester domains.
 * Replace the fallback configuration with an adapter that resolves the authenticated user
 * and that user's selected semester. The creation method must lock the current semester row
 * for the duration of the caller's transaction so concurrent requests cannot exceed the limit.
 */
public interface PlanContextProvider {

    PlanContext getCurrentContext();

    PlanContext getCurrentContextForPlanCreation();
}
