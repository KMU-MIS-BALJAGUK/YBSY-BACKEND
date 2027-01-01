package com.baljaguk.ybsy.domain.certificate.service;

import com.baljaguk.ybsy.domain.certificate.dto.*;
import com.baljaguk.ybsy.domain.certificate.entity.*;
import com.baljaguk.ybsy.domain.certificate.repository.*;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserCertificateService {
    private final UserCertificateRepository selections;
    private final CertificateRepository certificates;
    private final SemesterService semesters;
    private final Clock clock;

    public List<UserCertificateResponse> list(Long userId) {
        Long semesterId = semesters.currentForPlans(userId).id();
        return selections.findAllByUserIdAndSemesterIdOrderByCertificateIdAsc(userId, semesterId)
                .stream().map(UserCertificateResponse::from).toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserCertificateResponse create(Long userId, UserCertificateCreateRequest request) {
        Long semesterId = semesters.lockCurrentForPlans(userId).id();
        Certificate certificate = visibleCertificate(userId, request.certificateId());
        boolean equivalentPublicRound = !certificate.isCustom()
                && certificate.getName().equals("정보처리기사")
                && (certificate.getRound().equals("2027년 정기 1회 필기")
                    || certificate.getRound().equals("2027년 정기 1회 필기 (예정)"));
        if (selections.existsByUserIdAndSemesterIdAndCertificateId(userId, semesterId, certificate.getId())
                || (equivalentPublicRound && selections.existsEquivalentInformationProcessingRound(userId, semesterId))) {
            throw new BusinessException(ErrorCode.CERTIFICATE_ALREADY_SELECTED);
        }
        // 개인 회차는 이미 접수했을 수 있고, 미확인 공용 날짜로는 마감을 단정하지 않는다.
        checkPublicRegistration(certificate);
        UserCertificate selection = UserCertificate.create(userId, semesterId, certificate,
                request.prepWeeks() == null ? certificate.getPrepWeeks() : request.prepWeeks(),
                request.studyHours() == null ? certificate.getDefaultStudyHours() : request.studyHours());
        return UserCertificateResponse.from(selections.save(selection));
    }

    /** 원본 온보딩은 이미 선택한 회차의 준비 기간과 학습 시간을 갱신한다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserCertificateResponse saveForOnboarding(Long userId, Long certificateId, int weeks, java.math.BigDecimal hours) {
        Long semesterId = semesters.lockCurrentForPlans(userId).id();
        Certificate certificate = visibleCertificate(userId, certificateId);
        checkPublicRegistration(certificate);
        var existing = selections.findByUserIdAndSemesterIdAndCertificateId(userId, semesterId, certificateId);
        if (existing.isPresent()) {
            existing.get().change(weeks, hours);
            return UserCertificateResponse.from(existing.get());
        }
        return create(userId, new UserCertificateCreateRequest(certificateId, weeks, hours));
    }

    private Certificate visibleCertificate(Long userId, Long certificateId) {
        return certificates.findById(certificateId)
                .filter(c -> !c.isCustom() || userId.equals(c.getOwnerId()))
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private void checkPublicRegistration(Certificate certificate) {
        if (!certificate.isCustom() && certificate.isRegistrationVerified()
                && certificate.getApplyEnd().isBefore(LocalDate.now(clock.withZone(ZoneId.of("Asia/Seoul"))))) {
            throw new BusinessException(ErrorCode.CERTIFICATE_REGISTRATION_CLOSED);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserCertificateResponse update(Long userId, Long certificateId, UserCertificateUpdateRequest request) {
        Long semesterId = semesters.lockCurrentForPlans(userId).id();
        UserCertificate selection = find(userId, semesterId, certificateId);
        selection.change(request.prepWeeks() == null ? selection.getPrepWeeks() : request.prepWeeks(),
                request.studyHours() == null ? selection.getStudyHours() : request.studyHours());
        return UserCertificateResponse.from(selection);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long userId, Long certificateId) {
        Long semesterId = semesters.lockCurrentForPlans(userId).id();
        selections.delete(find(userId, semesterId, certificateId));
    }

    private UserCertificate find(Long userId, Long semesterId, Long certificateId) {
        return selections.findByUserIdAndSemesterIdAndCertificateId(userId, semesterId, certificateId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
