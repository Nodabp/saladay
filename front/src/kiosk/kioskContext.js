import { createContext, useContext, useEffect, useRef } from "react";

export const KioskContext = createContext({
    setIdleOverride: () => {},
    resetToStart: () => {},
});

export function useKiosk() {
    return useContext(KioskContext);
}

/**
 * 현재 화면의 무입력(idle) 동작을 조정한다.
 * - seconds: 무입력 허용 시간(초). 생략 시 기본값(VITE_KIOSK_IDLE_SECONDS)
 * - disabled: true면 idle 타이머를 끈다 (시작 화면, 결제 승인 중 등)
 * - onExpire: 카운트다운이 끝났을 때 기본 동작(처음 화면으로 이동) 대신 실행
 */
export function useKioskIdle({ seconds, disabled = false, onExpire } = {}) {
    const { setIdleOverride } = useKiosk();
    const onExpireRef = useRef(onExpire);

    useEffect(() => {
        onExpireRef.current = onExpire;
    });

    const hasOnExpire = typeof onExpire === "function";

    useEffect(() => {
        setIdleOverride({
            seconds,
            disabled,
            onExpire: hasOnExpire ? () => onExpireRef.current?.() : undefined,
        });
        return () => setIdleOverride(null);
    }, [seconds, disabled, hasOnExpire, setIdleOverride]);
}
