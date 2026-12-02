package com.baljaguk.ybsy.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * API 오류 코드 목록.
 * 공통 코드는 여기 두고, 도메인 전용 코드는 이름 앞에 도메인을 붙여 추가한다 (예: PLAN_LIMIT_EXCEEDED).
 * 프론트가 code 문자열로 분기하므로 한 번 배포한 code 는 이름을 바꾸지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 대상을 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),
    CONFLICT(HttpStatus.CONFLICT, "이미 존재하거나 충돌하는 요청입니다."),
    PLAN_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "학기당 계획은 최대 30개까지 등록할 수 있습니다."),
    PLAN_TITLE_DUPLICATED(HttpStatus.CONFLICT, "같은 학기에 같은 이름의 계획이 이미 있습니다."),
    PLAN_CONTEXT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "현재 사용자와 학기 정보를 확인할 수 없습니다."),
    PLAN_SEMESTER_START_REQUIRED(HttpStatus.CONFLICT, "날짜 기반 계획에는 현재 학기의 개강일이 필요합니다."),
    CATEGORY_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "내 유형은 최대 10개까지 등록할 수 있습니다."),
    CATEGORY_NAME_DUPLICATED(HttpStatus.CONFLICT, "같은 이름의 내 유형이 이미 있습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.");
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // 인증 (A)
    AUTH_REDIRECT_URI_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "허용되지 않은 redirectUri 입니다."),
    AUTH_GOOGLE_FAILED(HttpStatus.UNAUTHORIZED, "Google 로그인에 실패했습니다. 다시 시도해 주세요."),
    AUTH_GOOGLE_EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "이메일 인증이 끝난 Google 계정만 사용할 수 있습니다."),
    AUTH_EMAIL_ALREADY_USED(HttpStatus.CONFLICT, "이미 다른 계정에서 사용 중인 이메일입니다."),
    AUTH_GOOGLE_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "Google 서버와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    AUTH_REFRESH_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),

    // 사용자 · 프로필 (A)
    USER_DEMO_ACCOUNT_CANNOT_DELETE(HttpStatus.FORBIDDEN, "데모 계정은 탈퇴할 수 없습니다. 설정의 데이터 초기화를 이용해 주세요."), // 원본 P0040

    // 학기 (B)
    SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "학기를 찾을 수 없습니다."); // 원본 P0041. 남의 학기도 존재를 드러내지 않으려고 404

    private final HttpStatus status;
    private final String message;
}
