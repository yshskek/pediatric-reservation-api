package com.yshskek.reservation.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    DUPLICATE_PHONE(HttpStatus.CONFLICT, "이미 가입된 전화번호입니다."),
    CLINIC_NOT_FOUND(HttpStatus.NOT_FOUND, "병원을 찾을 수 없습니다."),
    TIME_SLOT_NOT_FOUND(HttpStatus.NOT_FOUND, "진료 시간을 찾을 수 없습니다."),
    DUPLICATE_TIME_SLOT(HttpStatus.CONFLICT, "같은 시간에 이미 진료 시간이 있습니다."),
    INVALID_CAPACITY(HttpStatus.BAD_REQUEST, "정원은 1명 이상이어야 합니다."),
    SLOT_FULL(HttpStatus.CONFLICT, "남은 자리가 없습니다."),
    DUPLICATE_RESERVATION(HttpStatus.CONFLICT, "같은 진료 시간에 이미 예약했습니다."),
    RESERVATION_NOT_FOUND(HttpStatus.NOT_FOUND, "예약을 찾을 수 없습니다."),
    NOT_RESERVATION_OWNER(HttpStatus.FORBIDDEN, "본인 예약만 취소할 수 있습니다."),
    ALREADY_CANCELED(HttpStatus.CONFLICT, "이미 취소된 예약입니다."),
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
