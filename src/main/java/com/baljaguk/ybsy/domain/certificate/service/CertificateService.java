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
}
