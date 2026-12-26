package com.baljaguk.ybsy.domain.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자가 하루(한국 날짜)에 AI 추천을 쓴 횟수. 원본처럼 (사용자, 날짜)가 PK 다.
 * 숫자는 {@code AiUsageRepository.increase} 로만 올린다. 읽고 나서 +1 해 저장하면 동시 요청에서 횟수가 빠진다.
 */
@Getter
@Entity
@Table(name = "ai_usage")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiUsage {

    @EmbeddedId
    private Id id;

    @Column(nullable = false)
    private int usedCount;

    @Embeddable
    public record Id(@Column(nullable = false) Long userId,
                     @Column(nullable = false) LocalDate usageDate) implements Serializable {
    }
}
