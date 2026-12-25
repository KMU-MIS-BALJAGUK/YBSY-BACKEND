package com.baljaguk.ybsy.domain.certificate.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/** 시행 기관 공고와 대조한 상태. 사용자 입력 회차도 확인 전 상태로 저장한다. */
public enum ScheduleStatus {
    VERIFIED, UNVERIFIED, ESTIMATED;

    /** DB에는 enum 이름을 유지하고 JSON에서만 소문자를 사용한다. */
    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static ScheduleStatus fromJson(String value) {
        return Arrays.stream(values())
                .filter(status -> status.toJson().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 일정 확인 상태입니다."));
    }
}
