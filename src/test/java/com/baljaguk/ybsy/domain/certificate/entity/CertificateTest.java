package com.baljaguk.ybsy.domain.certificate.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CertificateTest {
    private static final LocalDate START = LocalDate.of(2026, 4, 1);

    @Test
    @DisplayName("하루만 접수하는 회차를 만들 수 있다")
    void singleDay() {
        Certificate certificate = Certificate.of("시험", "1회", START, START, START.plusDays(1),
                16, BigDecimal.valueOf(40), null, null);
        assertThat(certificate.isCustom()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"-1,1", "1,1", "2,1"})
    @DisplayName("접수 기간이 역순이거나 마감일이 시험일 이후 또는 당일이면 거절한다")
    void dates(int end, int exam) {
        assertThatThrownBy(() -> Certificate.of("시험", "1회", START, START.plusDays(end), START.plusDays(exam),
                1, BigDecimal.ONE, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"0,8", "17,8", "8,0", "8,41", "8,1.25"})
    @DisplayName("준비 기간과 학습 시간의 범위 또는 저장 정밀도를 벗어나면 거절한다")
    void defaults(int weeks, BigDecimal hours) {
        assertThatThrownBy(() -> Certificate.of("시험", "1회", START, START, START.plusDays(1),
                weeks, hours, null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("이름이 없거나 공백이면 등록할 수 없다")
    void blankName(String name) {
        assertThatThrownBy(() -> create(name, "1회")).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("회차가 없거나 공백이면 등록할 수 없다")
    void blankRound(String round) {
        assertThatThrownBy(() -> create("시험", round)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    @DisplayName("이름과 회차는 1자와 100자를 모두 허용한다")
    void validLengths(int length) {
        Certificate saved = create("가".repeat(length), "회".repeat(length));
        assertThat(saved.getName()).hasSize(length);
        assertThat(saved.getRound()).hasSize(length);
    }

    @Test
    @DisplayName("101자 이름은 거절한다")
    void longName() {
        assertThatThrownBy(() -> create("가".repeat(101), "1회")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("101자 회차는 거절한다")
    void longRound() {
        assertThatThrownBy(() -> create("시험", "회".repeat(101))).isInstanceOf(IllegalArgumentException.class);
    }

    private Certificate create(String name, String round) {
        return Certificate.of(name, round, START, START, START.plusDays(1), 1, BigDecimal.ONE, null, null);
    }
}
