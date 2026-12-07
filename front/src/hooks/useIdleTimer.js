import { useCallback, useEffect, useRef, useState } from "react";

const ACTIVITY_EVENTS = ["pointerdown", "touchstart", "keydown", "wheel"];

/**
 * 무입력 감지 타이머.
 * timeoutSeconds 동안 입력이 없으면 경고 단계(remaining 카운트다운)에 들어가고,
 * countdownSeconds가 지나면 onExpire를 호출한다.
 * 경고 단계에서는 일반 입력으로 해제되지 않고 dismiss()로만 해제된다.
 */
export default function useIdleTimer({
    enabled,
    timeoutSeconds,
    countdownSeconds,
    onExpire,
    resetKey,
}) {
    const [remaining, setRemaining] = useState(null);
    const lastActivityRef = useRef(0);
    const warningRef = useRef(false);
    const expiringRef = useRef(false);
    const onExpireRef = useRef(onExpire);

    useEffect(() => {
        onExpireRef.current = onExpire;
    });

    const dismiss = useCallback(() => {
        lastActivityRef.current = Date.now();
        warningRef.current = false;
        setRemaining(null);
    }, []);

    useEffect(() => {
        // 화면 전환/설정 변경 시 타이머 초기화
        lastActivityRef.current = Date.now();
        warningRef.current = false;
        expiringRef.current = false;
        setRemaining(null);

        if (!enabled) return undefined;

        const onActivity = () => {
            if (!warningRef.current) lastActivityRef.current = Date.now();
        };
        ACTIVITY_EVENTS.forEach((t) =>
            window.addEventListener(t, onActivity, { capture: true, passive: true })
        );

        let deadline = 0;
        const tick = () => {
            const now = Date.now();
            if (!warningRef.current) {
                if (now - lastActivityRef.current >= timeoutSeconds * 1000) {
                    warningRef.current = true;
                    deadline = now + countdownSeconds * 1000;
                    setRemaining(countdownSeconds);
                }
                return;
            }
            const left = Math.max(0, Math.ceil((deadline - now) / 1000));
            setRemaining(left);
            if (left <= 0 && !expiringRef.current) {
                expiringRef.current = true;
                Promise.resolve()
                    .then(() => onExpireRef.current?.())
                    .catch((e) => console.error("idle expire 처리 실패", e));
            }
        };
        const timer = window.setInterval(tick, 250);

        return () => {
            window.clearInterval(timer);
            ACTIVITY_EVENTS.forEach((t) =>
                window.removeEventListener(t, onActivity, { capture: true })
            );
        };
    }, [enabled, timeoutSeconds, countdownSeconds, resetKey]);

    return { remaining, dismiss };
}
