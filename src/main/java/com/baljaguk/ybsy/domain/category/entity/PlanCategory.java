package com.baljaguk.ybsy.domain.category.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "plan_categories")
public class PlanCategory extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String name;

    protected PlanCategory() {
    }

    public static PlanCategory create(long userId, String name) {
        if (userId <= 0 || name == null || name.isBlank() || name.length() > 10) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "내 유형 이름은 1~10자여야 합니다.");
        }
        PlanCategory category = new PlanCategory();
        category.userId = userId;
        category.name = name;
        return category;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }
}
