package com.baljaguk.ybsy.domain.plan.service;

/** Contract for deleting study logs that belong to a plan before that plan is removed. */
public interface PlanStudyLogCleaner {

    void deleteByPlanIdAndUserIdAndSemesterId(long planId, long userId, long semesterId);
}
