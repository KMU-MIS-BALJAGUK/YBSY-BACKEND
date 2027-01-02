package com.baljaguk.ybsy.domain.plan.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

public enum PlanType {
    CLASS, ACTIVITY, PROJECT,
    /** 내 유형. categoryId 가 없으면 "기타". */
    CUSTOM;

    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static PlanType fromJson(String value) {
        return Arrays.stream(values())
                .filter(item -> item.toJson().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("허용하지 않는 PlanType 값입니다."));
    }
}
