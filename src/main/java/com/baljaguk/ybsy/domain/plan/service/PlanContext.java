package com.baljaguk.ybsy.domain.plan.service;

import java.time.LocalDate;

/** Current-user and current-semester data supplied by the authentication and semester domains. */
public record PlanContext(long userId, long semesterId, LocalDate semesterStartDate) {
}
