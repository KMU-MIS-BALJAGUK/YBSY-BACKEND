package com.baljaguk.ybsy.domain.certificate.service;

import com.baljaguk.ybsy.domain.certificate.dto.CertificateResponse;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CertificateService {

    private final CertificateRepository certificateRepository;

    public List<CertificateResponse> search(Long userId, String query) {
        String keyword = query == null ? "" : query.strip();
        return certificateRepository.searchVisible(userId, keyword).stream()
                .map(CertificateResponse::from)
                .toList();
    }

    /** 이 사용자가 볼 수 있는 회차(공용 또는 직접 추가)인지. 학습 기록을 저장하기 전에 확인한다. */
    public boolean isVisible(Long userId, Long certificateId) {
        return certificateRepository.findById(certificateId)
                .filter(certificate -> !certificate.isCustom() || userId.equals(certificate.getOwnerId()))
                .isPresent();
    }
}
