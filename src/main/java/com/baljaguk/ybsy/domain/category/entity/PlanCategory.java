package com.baljaguk.ybsy.domain.category.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 사용자가 직접 만든 계획 유형 (예: 결혼식, 알바). 이름만 있고 시간은 계획마다 정한다. */
@Getter
@Entity
@Table(name = "plan_categories")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlanCategory extends BaseTimeEntity {

    public static final int MAX_NAME_LENGTH = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = MAX_NAME_LENGTH)
    private String name;

    public static PlanCategory create(Long userId, String name) {
        String stripped = name == null ? "" : name.strip();
        if (userId == null || stripped.isEmpty() || stripped.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("사용자가 있고 이름이 1~" + MAX_NAME_LENGTH + "자여야 합니다");
        }
        PlanCategory category = new PlanCategory();
        category.userId = userId;
        category.name = stripped;
        return category;
    }
}
