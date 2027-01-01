package com.baljaguk.ybsy.domain.semester.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 사용자의 학기 하나와 그 학기 설정 (테이블 semesters).
 *
 * <p>사용자는 {@code User} 연관관계가 아니라 {@code userId} 값으로 둔다. semester 도메인이 user 도메인의
 * 엔티티에 의존하지 않게 하려는 것이다. 사용자와의 연결은 DB FK(ON DELETE CASCADE)가 지킨다.
 *
 * <p>TINYINT 컬럼에는 {@code @JdbcTypeCode(SqlTypes.TINYINT)} 를 붙인다. Hibernate 는 int·Integer 를 기본으로
 * INTEGER 로 보기 때문에, 붙이지 않으면 {@code ddl-auto: validate} 가 "타입이 다르다"며 서버 시작을 막는다.
 */
@Entity
@Table(name = "semesters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Semester extends BaseTimeEntity {

    /** 원본 기본값: 중간고사 8주차, 기말고사 15주차. */
    public static final int DEFAULT_MIDTERM_WEEK = 8;
    public static final int DEFAULT_FINAL_WEEK = 15;
    /** 한 학기는 16주 (원본 calc.ts TOTAL_WEEKS, DB chk_semesters_exam_weeks). */
    public static final int LAST_WEEK = 16;
    /** 원본 기본값: study_style default 'steady'. */
    public static final StudyStyle DEFAULT_STUDY_STYLE = StudyStyle.STEADY;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    /** 개강일. 온보딩 전엔 null. */
    private LocalDate semesterStart;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false)
    private int midtermWeek;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(nullable = false)
    private int finalWeek;

    /** 공부 성향. 원본처럼 비어 있을 수 없고 기본값은 꾸준형(STEADY). */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudyStyle studyStyle;

    // 요일별로 쓸 수 있는 시간(0~24). null = 아직 입력 안 함. 한 주 합계는 저장하지 않고 계산한다.
    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer monHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer tueHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer wedHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer thuHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer friHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer satHours;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer sunHours;

    private Semester(Long userId) {
        this.userId = userId;
        this.midtermWeek = DEFAULT_MIDTERM_WEEK;
        this.finalWeek = DEFAULT_FINAL_WEEK;
        this.studyStyle = DEFAULT_STUDY_STYLE;
    }

    /**
     * 설정이 비어 있는 학기. 개강일·요일별 시간은 null 이고, 시험 주차(8·15)와 공부 성향(꾸준형)은 원본 기본값이다.
     * 가입 직후 첫 학기를 만들 때 쓴다. 나머지는 온보딩에서 채운다.
     */
    public static Semester empty(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId 가 없습니다");
        }
        return new Semester(userId);
    }

    /**
     * 다음 학기 (원본 start_next_semester). 시험 주차·공부 성향·요일별 시간은 이전 학기에서 이어 쓰고, 개강일만 비운다.
     * 개강일이 비어 있으니 온보딩(설정) 중인 학기가 된다.
     */
    public static Semester nextOf(Semester previous) {
        Semester next = new Semester(previous.userId);
        next.midtermWeek = previous.midtermWeek;
        next.finalWeek = previous.finalWeek;
        next.studyStyle = previous.studyStyle;
        next.monHours = previous.monHours;
        next.tueHours = previous.tueHours;
        next.wedHours = previous.wedHours;
        next.thuHours = previous.thuHours;
        next.friHours = previous.friHours;
        next.satHours = previous.satHours;
        next.sunHours = previous.sunHours;
        return next;
    }

    /** 개강일을 정했는지. 정하지 않은 학기는 온보딩(설정) 중인 학기다. */
    public boolean hasStartDate() {
        return semesterStart != null;
    }

    /** 온보딩에 필요한 학기 설정(개강일 + 요일별 시간)을 마쳤는지 (원본 calc.ts isSemesterReady). */
    public boolean isReady() {
        return hasStartDate() && Stream.of(monHours, tueHours, wedHours, thuHours, friHours, satHours, sunHours)
                .allMatch(Objects::nonNull);
    }

    /**
     * 학기 설정을 한꺼번에 바꾼다 (온보딩·설정 화면, 원본 profiles.update + sync_current_semester).
     * DTO 검증을 통과했다면 예외가 날 일이 없다. 그래도 원본 CHECK 와 같은 규칙을 여기서 한 번 더 지킨다(팀 규칙).
     *
     * @param dailyHours 만들 때 이미 "각 0~24, 합계 1 이상"을 확인한 값
     * @throws IllegalArgumentException 개강일·공부 성향·요일별 시간이 없거나, 시험 주차가 1~16 밖이거나 중간 ≥ 기말
     */
    public void changeSettings(LocalDate semesterStart, int midtermWeek, int finalWeek, StudyStyle studyStyle,
                               DailyHours dailyHours) {
        if (semesterStart == null || studyStyle == null || dailyHours == null) {
            throw new IllegalArgumentException("개강일·공부 성향·요일별 시간은 비울 수 없습니다");
        }
        changeExamWeeks(midtermWeek, finalWeek);
        this.semesterStart = semesterStart;
        this.studyStyle = studyStyle;
        changeDailyHours(dailyHours);
    }

    /**
     * 학기 파일에서 가져온 설정. 개강일과 공부 성향은 그대로 두므로 온보딩 전(개강일 없음)에도 쓸 수 있다.
     *
     * @param dailyHours 파일에 없으면 null. 그러면 지금 값을 그대로 둔다
     * @throws IllegalArgumentException 시험 주차가 1~16 밖이거나 중간 ≥ 기말
     */
    public void applyImportedSettings(int midtermWeek, int finalWeek, DailyHours dailyHours) {
        changeExamWeeks(midtermWeek, finalWeek);
        if (dailyHours != null) {
            changeDailyHours(dailyHours);
        }
    }

    private void changeExamWeeks(int midtermWeek, int finalWeek) {
        if (!isExamWeek(midtermWeek) || !isExamWeek(finalWeek) || midtermWeek >= finalWeek) {
            throw new IllegalArgumentException(
                    "시험 주차는 1~" + LAST_WEEK + " 이고 중간고사가 기말고사보다 앞이어야 합니다: " + midtermWeek + ", " + finalWeek);
        }
        this.midtermWeek = midtermWeek;
        this.finalWeek = finalWeek;
    }

    private void changeDailyHours(DailyHours dailyHours) {
        this.monHours = dailyHours.mon();
        this.tueHours = dailyHours.tue();
        this.wedHours = dailyHours.wed();
        this.thuHours = dailyHours.thu();
        this.friHours = dailyHours.fri();
        this.satHours = dailyHours.sat();
        this.sunHours = dailyHours.sun();
    }

    private static boolean isExamWeek(int week) {
        return week >= 1 && week <= LAST_WEEK;
    }
}
