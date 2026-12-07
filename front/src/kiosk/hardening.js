/**
 * 키오스크 브라우저 동작 제한: 우클릭/길게누르기 메뉴, 핀치/ctrl+휠 확대,
 * 드래그, 텍스트 선택 등을 막는다. 반환값은 해제 함수.
 */
export function installKioskHardening() {
    const opts = { passive: false };
    const prevent = (e) => e.preventDefault();

    const onTouchMove = (e) => {
        if (e.touches && e.touches.length > 1) e.preventDefault(); // 핀치 줌
    };
    const onWheel = (e) => {
        if (e.ctrlKey) e.preventDefault(); // 트랙패드 핀치 / ctrl+휠 줌
    };
    const onKeyDown = (e) => {
        if ((e.ctrlKey || e.metaKey) && ["+", "-", "=", "0"].includes(e.key)) {
            e.preventDefault(); // 키보드 줌
        }
    };
    const onSelectStart = (e) => {
        const tag = e.target?.tagName;
        if (tag !== "INPUT" && tag !== "TEXTAREA") e.preventDefault();
    };

    const listeners = [
        ["contextmenu", prevent, opts],
        ["dragstart", prevent, opts],
        ["selectstart", onSelectStart, opts],
        ["gesturestart", prevent, opts], // iOS Safari
        ["touchmove", onTouchMove, opts],
        ["wheel", onWheel, opts],
        ["keydown", onKeyDown, opts],
    ];

    listeners.forEach(([type, fn, o]) => document.addEventListener(type, fn, o));
    return () => listeners.forEach(([type, fn, o]) => document.removeEventListener(type, fn, o));
}

/** 첫 시작 터치 시 한 번만 시도하는 전체화면 요청 (실패해도 무시). */
export function requestFullscreenBestEffort() {
    try {
        const el = document.documentElement;
        if (document.fullscreenElement || !el.requestFullscreen) return;
        el.requestFullscreen({ navigationUI: "hide" }).catch(() => {});
    } catch {
        // 지원하지 않는 환경
    }
}
