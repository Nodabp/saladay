// 토스페이먼츠 orderId 규칙: 영문 대소문자, 숫자, -, _, = 로 구성된 6~64자
const ORDER_ID_PATTERN = /^[A-Za-z0-9_=-]{6,64}$/;

/** 유효하지 않으면 null */
export function parseOrderId(value) {
    const v = (value ?? "").trim();
    return ORDER_ID_PATTERN.test(v) ? v : null;
}

/** 양의 정수(원) 금액. 유효하지 않으면 null */
export function parseAmount(value) {
    const v = (value ?? "").trim();
    if (!/^\d{1,12}$/.test(v)) return null;
    const n = Number(v);
    return Number.isSafeInteger(n) && n > 0 ? n : null;
}

/** 쿼리 문자열 생성 (값은 URL 인코딩, 빈 값은 생략) */
export function toQuery(params) {
    const qs = new URLSearchParams();
    Object.entries(params).forEach(([k, v]) => {
        if (v !== undefined && v !== null && v !== "") qs.set(k, String(v));
    });
    const s = qs.toString();
    return s ? `?${s}` : "";
}

/** 장바구니 -> 서버 요청 items. 가격은 절대 보내지 않는다. */
export function cartToOrderItems(cartItems) {
    return cartItems.map((item) => ({
        menuId: item.menuId,
        quantity: item.quantity,
        options: (item.options ?? []).map((opt) => ({
            optionId: opt.optionId,
            quantity: opt.quantity,
        })),
    }));
}
