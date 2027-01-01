package com.baljaguk.ybsy.domain.ai.repository;

import com.baljaguk.ybsy.domain.ai.entity.AiUsage;
import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AiUsageRepository extends JpaRepository<AiUsage, AiUsage.Id> {

    /**
     * 오늘 줄이 없으면 1로 만들고, 있으면 1 올린다 (원본 INSERT ... ON CONFLICT DO UPDATE).
     * DB 가 한 문장으로 처리하고 트랜잭션이 끝날 때까지 그 줄을 잠가서, 동시에 와도 횟수가 빠지지 않는다.
     * JPQL 에는 이 문법이 없어 네이티브 쿼리를 쓴다.
     */
    @Modifying
    @Query(value = """
            INSERT INTO ai_usage (user_id, usage_date, used_count) VALUES (:userId, :date, 1)
            ON DUPLICATE KEY UPDATE used_count = used_count + 1""", nativeQuery = true)
    void increase(Long userId, LocalDate date);

    @Query("select u.usedCount from AiUsage u where u.id.userId = :userId and u.id.usageDate = :date")
    int findUsedCount(Long userId, LocalDate date);
}
