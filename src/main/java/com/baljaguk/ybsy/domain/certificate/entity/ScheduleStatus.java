package com.baljaguk.ybsy.domain.certificate.entity;

/** 시행 기관 공고와 대조한 상태. 사용자 입력 회차도 확인 전 상태로 저장한다. */
public enum ScheduleStatus {
    VERIFIED, UNVERIFIED, ESTIMATED
}
