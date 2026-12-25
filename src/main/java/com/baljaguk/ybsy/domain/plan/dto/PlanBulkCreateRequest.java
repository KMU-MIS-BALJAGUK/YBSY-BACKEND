package com.baljaguk.ybsy.domain.plan.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PlanBulkCreateRequest(@NotEmpty @Size(max = 30) List<@NotNull @Valid PlanCreateRequest> plans) {}
