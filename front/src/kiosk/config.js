const env = import.meta.env;

function readSeconds(value, fallback, min = 1) {
    const n = Number(value);
    return Number.isFinite(n) && n >= min ? Math.floor(n) : fallback;
}

const idleSeconds = readSeconds(env.VITE_KIOSK_IDLE_SECONDS, 90, 10);

export const KIOSK_CONFIG = Object.freeze({
    /** 무입력 후 "계속 주문하시겠어요?" 안내까지의 시간(초) */
    idleSeconds,
    /** 결제(토스 위젯) 화면의 무입력 시간(초). 위젯 iframe 내부 터치는 감지되지 않으므로 더 길게 둔다. */
    checkoutIdleSeconds: readSeconds(
        env.VITE_KIOSK_CHECKOUT_IDLE_SECONDS,
        Math.max(180, idleSeconds * 2),
        30
    ),
    /** 안내 오버레이의 카운트다운(초) */
    idleCountdownSeconds: readSeconds(env.VITE_KIOSK_IDLE_COUNTDOWN_SECONDS, 15, 3),
    /** 주문 완료/실패 화면에서 처음 화면으로 돌아가기까지(초) */
    completeReturnSeconds: readSeconds(env.VITE_KIOSK_COMPLETE_SECONDS, 10, 3),
    /** 오류 화면에서 자동으로 처음 화면으로 돌아가기까지(초) */
    errorReturnSeconds: 30,
});
