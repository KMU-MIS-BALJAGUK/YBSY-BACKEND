package com.baljaguk.ybsy.domain.plan.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** 학점·주차·요일의 소수부가 Bean Validation 전에 잘리지 않도록 정수 토큰만 받는다. */
public final class PlanIntegerDeserializer extends ValueDeserializer<Integer> {
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            return context.reportInputMismatch(Integer.class, "정수로 입력하세요.");
        }
        return parser.getIntValue();
    }
}
