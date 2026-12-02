package com.baljaguk.ybsy.domain.semester.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/**
 * 공부 성향 (원본 profiles.study_style).
 *
 * <ul>
 *   <li>DB: enum 이름 그대로 저장한다 ({@code @Enumerated(STRING)} → STEADY · NORMAL · CRAM).
 *       이름을 바꾸면 이미 저장된 값을 읽지 못하므로 배포 후에는 바꾸지 않는다.</li>
 *   <li>JSON: 소문자로 주고받는다 ("steady" · "normal" · "cram"). 프론트 calc.ts 가 이 세 값만 알아듣고,
 *       모르는 값은 모두 꾸준형으로 계산하기 때문에 원본과 같은 값을 써야 한다.</li>
 * </ul>
 */
public enum StudyStyle {

    /** 꾸준히 */
    STEADY,

    /** 보통 (조금 몰아서) */
    NORMAL,

    /** 벼락치기 */
    CRAM;

    /** 응답 JSON 값. 예: NORMAL → "normal" */
    @JsonValue
    public String toJson() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * 요청 JSON 값을 읽는다. 모르는 값은 조용히 넘기지 않고 예외를 던져 400 이 되게 한다
     * (프론트처럼 모르는 값을 꾸준형으로 취급하면 잘못된 값이 그대로 저장된다).
     */
    @JsonCreator
    public static StudyStyle fromJson(String value) {
        return Arrays.stream(values())
                .filter(style -> style.toJson().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "studyStyle 은 steady, normal, cram 중 하나여야 합니다: " + value));
    }
}
