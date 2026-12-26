package com.baljaguk.ybsy.domain.certificate.service;

import com.baljaguk.ybsy.domain.certificate.dto.CustomCertificateCreateRequest;
import com.baljaguk.ybsy.domain.certificate.dto.UserCertificateResponse;
import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.entity.UserCertificate;
import com.baljaguk.ybsy.domain.certificate.repository.CertificateRepository;
import com.baljaguk.ybsy.domain.certificate.repository.UserCertificateRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.service.CurrentSemesterService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.Clock;
import java.time.ZoneId;
import java.net.URI;
import java.net.URISyntaxException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomCertificateService {
    private static final int OWN_LIMIT = 20;
    private static final LocalDate MIN_DATE = LocalDate.of(1000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);
    private final CertificateRepository certificates;
    private final UserCertificateRepository selections;
    private final SemesterService semesters;
    private final CurrentSemesterService currentSemester;
    private final UserCertificateService userCertificates;
    private final Clock clock;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserCertificateResponse create(Long userId, CustomCertificateCreateRequest request) {
        return create(userId, request, false);
    }

    private UserCertificateResponse create(Long userId, CustomCertificateCreateRequest request, boolean onboarding) {
        // 현재 학기 잠금은 사용자 프로필을 먼저 잠그므로 학기 전환과 등록 개수 검사를 직렬화한다.
        Long semesterId = semesters.lockCurrentForPlans(userId).id();
        if (certificates.countByOwnerId(userId) >= OWN_LIMIT) {
            throw new BusinessException(ErrorCode.CERTIFICATE_OWN_LIMIT_EXCEEDED);
        }
        String name = request.name().strip();
        String round = request.round() == null || request.round().isBlank() ? "직접 추가" : request.round().strip();
        if (certificates.existsByOwnerIdAndNameAndRound(userId, name, round)) {
            throw new BusinessException(ErrorCode.CERTIFICATE_DUPLICATED);
        }
        if (!validDate(request.examDate()) || (request.applyEnd() != null && !validDate(request.applyEnd()))
                || (request.applyStart() != null && !validDate(request.applyStart()))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        LocalDate end = request.applyEnd() == null ? request.examDate().minusDays(1) : request.applyEnd();
        LocalDate start = request.applyStart() == null ? end : request.applyStart();
        if (!validDate(start) || !validDate(end) || start.isAfter(end) || !end.isBefore(request.examDate())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        String source = request.sourceUrl() == null || request.sourceUrl().isBlank() ? null : request.sourceUrl().strip();
        if (!validSource(source)) throw new BusinessException(ErrorCode.INVALID_INPUT);
        Certificate certificate = certificates.save(Certificate.custom(name, round, start, end, request.examDate(),
                request.prepWeeks(), request.studyHours(), source, userId,
                onboarding || request.applyStart() == null, request.applyEnd() == null));
        UserCertificate selection = selections.save(UserCertificate.create(userId, semesterId, certificate,
                request.prepWeeks(), request.studyHours()));
        return UserCertificateResponse.from(selection);
    }

    /** 온보딩은 이름과 시험일이 같은 본인 회차를 우선 재사용한다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserCertificateResponse saveForOnboarding(Long userId, String name, LocalDate examDate, int weeks, java.math.BigDecimal hours) {
        semesters.lockCurrentForPlans(userId);
        LocalDate today = LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul")));
        if (!validDate(examDate) || !examDate.isAfter(today)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        var existing = certificates.findFirstByOwnerIdAndNameAndExamDateOrderByIdAsc(userId, name, examDate);
        if (existing.isPresent()) return userCertificates.saveForOnboarding(userId, existing.get().getId(), weeks, hours);
        String round = examDate.getMonthValue() + "월 " + examDate.getDayOfMonth() + "일 시험";
        if (certificates.existsByOwnerIdAndNameAndRound(userId, name, round)) round = examDate.getYear() + "년 " + round;
        return create(userId, new CustomCertificateCreateRequest(name, round, today, null, examDate, weeks, hours, null), true);
    }

    private boolean validDate(LocalDate date) {
        return date != null && !date.isBefore(MIN_DATE) && !date.isAfter(MAX_DATE);
    }

    private boolean validSource(String source) {
        if (source == null) return true;
        try {
            URI uri = new URI(source);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long userId, Long id) {
        // 계정 전체에 공유되는 회차이므로 현재 학기가 없어도 본인 데이터는 삭제할 수 있다.
        currentSemester.getForUpdate(userId);
        Certificate certificate = certificates.findByIdAndOwnerId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        certificates.delete(certificate);
    }
}
