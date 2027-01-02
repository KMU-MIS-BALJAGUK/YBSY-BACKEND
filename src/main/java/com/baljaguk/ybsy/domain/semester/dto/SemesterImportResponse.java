package com.baljaguk.ybsy.domain.semester.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SemesterImportResponse(@Schema(description = "추가된 계획 수", example = "7") int importedPlanCount) {
}
