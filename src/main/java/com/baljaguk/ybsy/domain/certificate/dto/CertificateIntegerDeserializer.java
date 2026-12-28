package com.baljaguk.ybsy.domain.certificate.dto;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** 정수 필드에 전달된 소수나 문자열이 변환 과정에서 잘리지 않도록 한다. */
public final class CertificateIntegerDeserializer extends ValueDeserializer<Integer> {
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            return context.reportInputMismatch(Integer.class, "정수로 입력하세요.");
        }
        return parser.getIntValue();
    }
}
