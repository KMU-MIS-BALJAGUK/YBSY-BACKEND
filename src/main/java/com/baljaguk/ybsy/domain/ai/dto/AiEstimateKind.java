package com.baljaguk.ybsy.domain.ai.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/** 시간 추천 종류. 원본의 timetable 은 입력과 답이 달라 POST /ai/timetable 로 나눴다. onboarding 은 후속 이슈(#48). */
public enum AiEstimateKind {
    /** 계획 하나의 주당 시간. */
    PLAN,
    /** 요일별로 쓸 수 있는 시간. */
    AVAILABLE;

    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static AiEstimateKind fromJson(String value) {
        return Arrays.stream(values())
                .filter(item -> item.toJson().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("허용하지 않는 추천 종류입니다."));
    }
}
