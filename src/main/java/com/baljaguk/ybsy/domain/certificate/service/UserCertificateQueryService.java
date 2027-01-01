package com.baljaguk.ybsy.domain.certificate.service;

import com.baljaguk.ybsy.domain.certificate.repository.UserCertificateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserCertificateQueryService {
    private final UserCertificateRepository repository;
    public boolean hasSelections(Long userId, Long semesterId) {
        return repository.existsByUserIdAndSemesterId(userId, semesterId);
    }
}
