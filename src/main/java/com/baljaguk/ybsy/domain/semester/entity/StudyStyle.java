package com.baljaguk.ybsy.domain.semester.entity;

/**
 * 공부 성향 (원본 profiles.study_style). DB 에는 enum 이름 문자열로 저장한다(@Enumerated(STRING)).
 * 이름은 배포 후 바꾸지 않는다. 바꾸면 이미 저장된 값을 읽지 못한다.
 */
public enum StudyStyle {

    /** 꾸준히 */
    STEADY,

    /** 조금 몰아서 */
    SOMEWHAT_CRAM,

    /** 벼락치기 */
    CRAM
}
