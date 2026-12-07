package com.saladay.common.web;

import org.springframework.http.HttpStatus;

/**
 * Error codes of the kiosk API and the admin back office ({@code code} property of the ProblemDetail).
 * The front-end branches on the code and shows {@code detail} (Korean) to the customer.
 */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다."),
    INVALID_PHONE(HttpStatus.BAD_REQUEST, "휴대폰 번호는 010으로 시작하는 11자리 숫자로 입력해 주세요."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."),
    EMPTY_CART(HttpStatus.BAD_REQUEST, "장바구니가 비어 있습니다."),
    INVALID_OPTION(HttpStatus.BAD_REQUEST, "선택할 수 없는 옵션입니다."),
    REQUIRED_OPTION_MISSING(HttpStatus.BAD_REQUEST, "필수 옵션을 선택해 주세요."),
    MENU_UNAVAILABLE(HttpStatus.CONFLICT, "주문할 수 없는 메뉴가 있습니다."),
    INSUFFICIENT_POINTS(HttpStatus.BAD_REQUEST, "사용할 수 있는 포인트가 부족합니다."),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."),
    ORDER_NOT_CANCELLABLE(HttpStatus.CONFLICT, "취소할 수 없는 주문입니다."),
    ORDER_NOT_PAYABLE(HttpStatus.CONFLICT, "결제할 수 없는 주문입니다."),
    AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "결제 금액이 주문 금액과 다릅니다."),
    PAYMENT_REJECTED(HttpStatus.PAYMENT_REQUIRED, "결제가 승인되지 않았습니다."),
    PAYMENT_GATEWAY_ERROR(HttpStatus.BAD_GATEWAY, "결제사와 통신하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    PAYMENT_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "결제 설정이 되어 있지 않습니다. 직원에게 문의해 주세요."),
    REFUND_REJECTED(HttpStatus.CONFLICT, "결제사가 환불을 거절했습니다."),
    INVALID_IMAGE(HttpStatus.BAD_REQUEST, "JPG, PNG, WEBP, GIF 이미지(5MB 이하)만 올릴 수 있습니다."),
    DUPLICATE_NAME(HttpStatus.CONFLICT, "같은 이름이 이미 있습니다."),
    CATEGORY_IN_USE(HttpStatus.CONFLICT, "메뉴가 남아 있는 카테고리는 삭제할 수 없습니다."),
    ORDER_NOT_COMPLETABLE(HttpStatus.CONFLICT, "결제 완료 상태의 주문만 완료 처리할 수 있습니다."),
    LAST_ADMIN(HttpStatus.CONFLICT, "사용 중인 ADMIN 계정이 최소 1개는 있어야 합니다."),
    WRONG_PASSWORD(HttpStatus.BAD_REQUEST, "현재 비밀번호가 올바르지 않습니다."),
    INVALID_POINT_ADJUSTMENT(HttpStatus.BAD_REQUEST, "포인트 조정 값이 올바르지 않습니다."),
    CONCURRENT_UPDATE(HttpStatus.CONFLICT, "다른 요청과 충돌했습니다. 다시 시도해 주세요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "일시적인 오류가 발생했습니다. 직원에게 문의해 주세요.");

    private final HttpStatus status;
    private final String defaultDetail;

    ErrorCode(HttpStatus status, String defaultDetail) {
        this.status = status;
        this.defaultDetail = defaultDetail;
    }

    public HttpStatus status() { return status; }
    public String defaultDetail() { return defaultDetail; }
}
