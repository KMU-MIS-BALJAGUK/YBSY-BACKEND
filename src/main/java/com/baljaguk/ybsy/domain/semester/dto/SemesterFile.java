package com.baljaguk.ybsy.domain.semester.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanIntegerDeserializer;
import com.baljaguk.ybsy.domain.plan.entity.ExamOnly;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 회고 화면에서 내려받은 학기 파일 (원본 semester-file.ts fileSchema, version 1).
 * 이미 내려받은 파일도 읽어야 해서 칸 이름을 원본(midterm_week 등) 그대로 받는다.
 * 불러올 때 쓰지 않는 exported_at·semester_start·categories·summary 는 받아도 무시한다.
 */
public record SemesterFile(
        @Schema(example = SemesterFile.KIND) String kind,
        @Schema(example = "1") Integer version,
        @NotNull @Valid Settings semester,
        @NotNull @Size(max = 30) List<@NotNull @Valid FilePlan> plans
) {

    static final String KIND = "hakgi-yebo-semester";
    private static final int VERSION = 1;

    @Schema(hidden = true)
    @AssertTrue(message = "학기예보에서 내려받은 파일이 아니에요.")
    public boolean isSupported() {
        return KIND.equals(kind) && Integer.valueOf(VERSION).equals(version);
    }

    public record Settings(
            @JsonProperty("midterm_week") @JsonDeserialize(using = PlanIntegerDeserializer.class)
            @NotNull @Min(1) @Max(Semester.LAST_WEEK) Integer midtermWeek,
            @JsonProperty("final_week") @JsonDeserialize(using = PlanIntegerDeserializer.class)
            @NotNull @Min(1) @Max(Semester.LAST_WEEK) Integer finalWeek,
            @Schema(description = "월~일 7개. 설정하지 않았으면 null")
            @JsonProperty("daily_hours") @JsonDeserialize(contentUsing = PlanIntegerDeserializer.class)
            @Size(min = 7, max = 7) List<@NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer> dailyHours
    ) {

        /** 검증을 통과한 뒤에만 부른다. 파일에 요일별 시간이 없으면 null. */
        public DailyHours toDailyHours() {
            return dailyHours == null ? null : new DailyHours(dailyHours.get(0), dailyHours.get(1), dailyHours.get(2),
                    dailyHours.get(3), dailyHours.get(4), dailyHours.get(5), dailyHours.get(6));
        }
    }

    public record FilePlan(
            @NotBlank @Size(max = 30) String title,
            @NotNull @Pattern(regexp = "class|activity|project|custom") String type,
            @JsonDeserialize(using = PlanIntegerDeserializer.class) @Min(1) @Max(12) Integer credits,
            @JsonProperty("no_exam") Boolean noExam,
            @JsonProperty("exam_only") ExamOnly examOnly,
            @JsonProperty("study_days") @JsonDeserialize(contentUsing = PlanIntegerDeserializer.class)
            @Size(max = 7) List<@NotNull @Min(0) @Max(6) Integer> studyDays,
            @JsonProperty("load_level") @NotNull PlanLoadLevel loadLevel,
            @JsonProperty("start_week") @JsonDeserialize(using = PlanIntegerDeserializer.class)
            @NotNull @Min(1) @Max(Semester.LAST_WEEK) Integer startWeek,
            @JsonProperty("end_week") @JsonDeserialize(using = PlanIntegerDeserializer.class)
            @NotNull @Min(1) @Max(Semester.LAST_WEEK) Integer endWeek,
            @JsonProperty("hours_per_week") @NotNull @DecimalMin("0.5") @DecimalMax("60") BigDecimal hoursPerWeek,
            @NotNull PlanPriority priority
    ) {

        @Schema(hidden = true)
        @AssertTrue(message = "주당 시간은 0.5시간 단위여야 해요.")
        public boolean isHoursStepValid() {
            return hoursPerWeek == null || Plan.isHalfHourIncrement(hoursPerWeek);
        }

        /** 이 서버는 수업에 학점이 꼭 있어야 한다 (ck_plans_class). */
        @Schema(hidden = true)
        @AssertTrue(message = "수업에는 학점이 있어야 해요.")
        public boolean isCreditsPresentForClass() {
            return !"class".equals(type) || credits != null;
        }

        /** 계획 등록 요청으로 바꾼다. 학기마다 날짜가 달라서 주차만 옮기고 날짜는 비운다. */
        public PlanCreateRequest toCreateRequest() {
            // TODO: 내 유형(plan_categories)이 생기면 custom 을 같은 이름의 내 유형으로 연결한다. 그전까지는 원본의 대체값인 활동으로 넣는다.
            PlanType planType = "custom".equals(type) ? PlanType.ACTIVITY : PlanType.fromJson(type);
            boolean isClass = planType == PlanType.CLASS;
            boolean withoutExam = isClass && Boolean.TRUE.equals(noExam);
            return new PlanCreateRequest(title, planType, isClass ? credits : null, loadLevel,
                    Math.min(startWeek, endWeek), endWeek, null, null, hoursPerWeek, priority, null,
                    withoutExam, isClass && !withoutExam ? examOnly : null,
                    studyDays == null ? null : studyDays.stream().distinct().toList());
        }
    }
}
