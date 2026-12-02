package com.baljaguk.ybsy.domain.semester.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** 프론트 calc.ts 와 같은 값(steady · normal · cram)으로 주고받는지. Spring 없이 도는 단위 테스트. */
class StudyStyleTest {

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    @DisplayName("JSON 으로 내보낼 때는 소문자다")
    void writesLowercase() {
        assertThat(objectMapper.writeValueAsString(StudyStyle.STEADY)).isEqualTo("\"steady\"");
        assertThat(objectMapper.writeValueAsString(StudyStyle.NORMAL)).isEqualTo("\"normal\"");
        assertThat(objectMapper.writeValueAsString(StudyStyle.CRAM)).isEqualTo("\"cram\"");
    }

    @Test
    @DisplayName("소문자 JSON 값을 enum 으로 읽는다")
    void readsLowercase() {
        assertThat(objectMapper.readValue("\"normal\"", StudyStyle.class)).isEqualTo(StudyStyle.NORMAL);
    }

    @Test
    @DisplayName("모르는 값이나 대문자 enum 이름은 거부한다")
    void rejectsUnknown() {
        assertThatThrownBy(() -> objectMapper.readValue("\"somewhat_cram\"", StudyStyle.class))
                .isInstanceOf(JacksonException.class);
        assertThatThrownBy(() -> objectMapper.readValue("\"NORMAL\"", StudyStyle.class))
                .isInstanceOf(JacksonException.class);
    }
}
