package com.baljaguk.ybsy.domain.certificate.repository;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

    // 두 종류의 회차 모두에 검색 조건을 적용한다. LOCATE로 %와 _도 문자 그대로 검색한다.
    @Query("""
            SELECT c FROM Certificate c
             WHERE (c.ownerId IS NULL OR c.ownerId = :userId)
               AND (:keyword = '' OR LOCATE(LOWER(:keyword), LOWER(c.name)) > 0)
             ORDER BY c.name, c.examDate, c.id
            """)
    List<Certificate> searchVisible(@Param("userId") Long userId, @Param("keyword") String keyword);
}
