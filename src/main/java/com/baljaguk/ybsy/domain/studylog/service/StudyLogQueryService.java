package com.baljaguk.ybsy.domain.studylog.service;

import com.baljaguk.ybsy.domain.studylog.repository.StudyLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 빈 학기 판단에서 SemesterService 가 호출한다. StudyLogService 와 SemesterService 의 순환 의존을 피한다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyLogQueryService {

    private final StudyLogRepository studyLogRepository;

    public boolean hasLogs(Long userId, Long semesterId) {
        return studyLogRepository.existsByUserIdAndSemesterId(userId, semesterId);
    }
}
