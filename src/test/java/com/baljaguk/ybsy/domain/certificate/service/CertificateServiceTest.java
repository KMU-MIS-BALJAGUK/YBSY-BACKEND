package com.baljaguk.ybsy.domain.certificate.service;

import static org.mockito.Mockito.verify;

import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CertificateServiceTest {
    @Mock private CertificateRepository repository;
    @InjectMocks private CertificateService service;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("검색어가 없거나 공백이면 로그인 사용자의 전체 목록을 요청한다")
    void all(String query) {
        service.search(7L, query);
        verify(repository).searchVisible(7L, "");
    }

    @Test
    @DisplayName("검색어 양 끝의 공백만 제거한다")
    void strip() {
        service.search(7L, "  시험 과목  ");
        verify(repository).searchVisible(7L, "시험 과목");
    }
}
