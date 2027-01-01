package com.baljaguk.ybsy.domain.ai.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/** 추천 종류. 원본의 timetable·onboarding 은 후속 이슈에서 추가한다. */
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
