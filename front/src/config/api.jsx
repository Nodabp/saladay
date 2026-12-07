import axios from "axios";

const host = (import.meta.env.VITE_API_SERVER_HOST ?? "").replace(/\/+$/, "");

const api = axios.create({
    baseURL: `${host}/api/`,
    timeout: 10_000,
    headers: { "Content-Type": "application/json" },
});

// 서버 오류 코드(ProblemDetail.code) -> 키오스크 안내 문구
const ERROR_MESSAGES = {
    MENU_UNAVAILABLE: "품절되었거나 판매하지 않는 메뉴가 있어요. 메뉴를 다시 확인해 주세요.",
    INVALID_OPTION: "선택할 수 없는 옵션이 포함되어 있어요. 다시 담아 주세요.",
    REQUIRED_OPTION_MISSING: "필수 옵션을 선택하지 않은 메뉴가 있어요. 옵션을 선택해 주세요.",
    EMPTY_CART: "장바구니가 비어 있어요. 메뉴를 담아 주세요.",
    INSUFFICIENT_POINTS: "사용할 수 있는 포인트를 초과했어요. 포인트를 다시 입력해 주세요.",
    INVALID_PHONE: "휴대폰 번호를 올바르게 입력해 주세요. (010으로 시작하는 11자리)",
    ORDER_NOT_CANCELLABLE: "이미 처리되어 취소할 수 없는 주문이에요. 직원에게 문의해 주세요.",
    ORDER_NOT_PAYABLE: "결제할 수 없는 주문이에요. 처음부터 다시 주문해 주세요.",
    AMOUNT_MISMATCH: "결제 금액이 주문 금액과 달라요. 처음부터 다시 주문해 주세요.",
    PAYMENT_REJECTED: "결제가 승인되지 않았어요. 다른 결제 수단으로 다시 시도해 주세요.",
    PAYMENT_GATEWAY_ERROR: "결제 확인 중 통신 문제가 생겼어요. 다시 확인해 주세요.",
    PAYMENT_NOT_CONFIGURED: "결제 시스템이 준비되지 않았어요. 직원에게 문의해 주세요.",
    ORDER_NOT_FOUND: "주문 정보를 찾을 수 없어요. 처음부터 다시 주문해 주세요.",
    VALIDATION_FAILED: "입력한 정보가 올바르지 않아요. 다시 확인해 주세요.",
};

const NETWORK_MESSAGE = "서버와 연결할 수 없어요. 네트워크 상태를 확인하고 다시 시도해 주세요.";
const TIMEOUT_MESSAGE = "서버 응답이 늦어지고 있어요. 잠시 후 다시 시도해 주세요.";
const DEFAULT_MESSAGE = "일시적인 오류가 발생했어요. 잠시 후 다시 시도해 주세요.";

/**
 * axios 오류 -> { status, code, message, data }
 * code/detail은 서버 ProblemDetail에서 읽는다. 알려진 code는 화면용 한국어 문구를 우선한다.
 * data는 ProblemDetail 원본(menuId, tossCode 등 추가 속성 접근용).
 */
export function toApiError(error) {
    const res = error?.response;
    if (!res) {
        const timeout = error?.code === "ECONNABORTED" || error?.code === "ETIMEDOUT";
        return {
            status: 0,
            code: timeout ? "TIMEOUT" : "NETWORK_ERROR",
            message: timeout ? TIMEOUT_MESSAGE : NETWORK_MESSAGE,
            data: null,
        };
    }
    const data = res.data && typeof res.data === "object" ? res.data : {};
    const code = typeof data.code === "string" ? data.code : null;
    const detail = typeof data.detail === "string" && data.detail.trim() ? data.detail : null;
    return {
        status: res.status,
        code,
        message: (code && ERROR_MESSAGES[code]) || detail || DEFAULT_MESSAGE,
        data,
    };
}

export const getMenuList = async () => {
    const res = await api.get("menus/all");
    return res.data;
};

/** 회원 식별(없으면 생성). { memberId, maskedPhone, availablePoints, newMember } */
export const identifyMember = async (phoneNumber) => {
    const res = await api.post("members/identify", { phoneNumber });
    return res.data;
};

/** 가격 미리보기. req = { memberId, pointsToUse, items } */
export const quoteOrder = async (req) => {
    const res = await api.post("orders/quote", req);
    return res.data;
};

/** 주문 생성. req는 quote와 동일 */
export const createOrder = async (req) => {
    const res = await api.post("orders", req);
    return res.data;
};

export const getOrder = async (orderNumber) => {
    const res = await api.get(`orders/${encodeURIComponent(orderNumber)}`);
    return res.data;
};

export const cancelOrder = async (orderNumber) => {
    const res = await api.post(`orders/${encodeURIComponent(orderNumber)}/cancel`);
    return res.data;
};

/** 토스 결제 승인(서버는 멱등). 승인은 시간이 걸릴 수 있어 타임아웃을 늘린다. */
export const confirmTossPayment = async ({ paymentKey, orderId, amount }) => {
    const res = await api.post(
        "payments/toss/confirm",
        { paymentKey, orderId, amount },
        { timeout: 30_000 }
    );
    return res.data;
};

export const reportTossFail = async ({ orderId, code, message }) => {
    const res = await api.post("payments/toss/fail", { orderId, code, message });
    return res.data;
};
