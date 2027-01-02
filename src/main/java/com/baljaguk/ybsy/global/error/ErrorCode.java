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

    // 계획 (C)
    PLAN_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "학기당 계획은 최대 30개까지 등록할 수 있습니다."), // P0030
    PLAN_TITLE_DUPLICATED(HttpStatus.CONFLICT, "이번 학기에 같은 제목의 계획이 있습니다."),
    PLAN_INVALID_PERIOD(HttpStatus.BAD_REQUEST, "1~16주차 안에서 시작과 끝을 주차 또는 날짜로 입력하세요."),
    PLAN_INVALID_CLASS_OPTION(HttpStatus.BAD_REQUEST, "수업 학점과 시험 옵션을 확인하세요."),

    // 내 유형 (B)
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "내 유형을 찾을 수 없습니다."),
    CATEGORY_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "내 유형은 10개까지 만들 수 있어요."), // 원본 P0032
    CATEGORY_NAME_DUPLICATED(HttpStatus.CONFLICT, "같은 이름의 유형이 이미 있어요."),

    // 자격증 선택 (C)
    CERTIFICATE_OWN_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "직접 추가한 자격증은 최대 20개입니다."),
    CERTIFICATE_DUPLICATED(HttpStatus.CONFLICT, "같은 이름과 회차의 자격증이 이미 있습니다."),
    CERTIFICATE_REGISTRATION_CLOSED(HttpStatus.CONFLICT, "접수가 마감된 회차입니다."),
    CERTIFICATE_ALREADY_SELECTED(HttpStatus.CONFLICT, "이번 학기에 이미 선택한 회차입니다."),

    // 학기 (B)
    SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "학기를 찾을 수 없습니다."), // 원본 P0041. 남의 학기도 존재를 드러내지 않으려고 404

    // AI (B)
    AI_QUOTA_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AI 추천은 하루 20번까지 쓸 수 있어요. 내일 다시 시도하세요."), // 원본 P0031
    AI_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "AI 사용량이 많아요. 잠시 뒤 다시 시도하세요."),
    AI_REFUSED(HttpStatus.UNPROCESSABLE_CONTENT, "이 설명으로는 추천하기 어려워요. 다르게 설명해 보세요."),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 AI 추천을 쓸 수 없어요. 직접 골라 주세요."),
    AI_FAILED(HttpStatus.BAD_GATEWAY, "AI 추천을 받지 못했어요. 잠시 뒤 다시 시도하세요.");

    private final HttpStatus status;
    private final String message;
}
