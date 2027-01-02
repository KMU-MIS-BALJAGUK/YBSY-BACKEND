package com.baljaguk.ybsy.domain.semester.service;

import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.service.PlanService;
import com.baljaguk.ybsy.domain.semester.dto.SemesterFile;
import com.baljaguk.ybsy.domain.semester.dto.SemesterImportRequest;
import com.baljaguk.ybsy.domain.semester.dto.SemesterImportResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학기 파일 불러오기 (FR-08-4, 원본 useImportSemesterFile).
 * PlanService 가 이미 SemesterService 를 쓰고 있어서, SemesterService 에 넣으면 서로를 참조하게 된다. 그래서 따로 둔다.
 */
@Service
@RequiredArgsConstructor
public class SemesterImportService {

    private final SemesterService semesterService;
    private final PlanService planService;

    /**
     * 파일의 계획을 지금 학기에 더한다. 있던 계획은 지우지 않는다.
     * 원본은 화면에서 나눠 저장해 일부만 남을 수 있었다. 여기서는 한 트랜잭션이라 하나라도 실패하면 전부 취소된다.
     * 30개 제한과 제목 중복은 일괄 등록({@code createBulk})이 검사한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SemesterImportResponse importFile(Long userId, SemesterImportRequest request) {
        semesterService.lockCurrentForPlans(userId); // 지금 학기가 없으면 404. 끝날 때까지 전환·다른 등록과 섞이지 않는다
        SemesterFile file = request.file();

        if (Boolean.TRUE.equals(request.withSettings())) {
            SemesterFile.Settings settings = file.semester();
            semesterService.applyImportedSettings(userId, settings.midtermWeek(), settings.finalWeek(),
                    settings.toDailyHours());
        }
        if (!file.plans().isEmpty()) { // 설정만 있는 파일도 정상이다
            planService.createBulk(userId, new PlanBulkCreateRequest(
                    file.plans().stream().map(SemesterFile.FilePlan::toCreateRequest).toList()));
        }
        return new SemesterImportResponse(file.plans().size());
    }
}
