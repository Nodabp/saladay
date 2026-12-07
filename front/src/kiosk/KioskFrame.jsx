import { useCallback, useEffect, useMemo, useRef, useState, useSyncExternalStore } from "react";
import { Outlet, useLocation, useNavigate } from "react-router-dom";
import { KioskContext } from "./kioskContext.js";
import { KIOSK_CONFIG } from "./config.js";
import { installKioskHardening } from "./hardening.js";
import IdleOverlay from "./IdleOverlay.jsx";
import useIdleTimer from "../hooks/useIdleTimer.js";
import { WifiOff } from "lucide-react";
import ErrorScreen from "../component/common/ErrorScreen.jsx";

function subscribeOnline(callback) {
    window.addEventListener("online", callback);
    window.addEventListener("offline", callback);
    return () => {
        window.removeEventListener("online", callback);
        window.removeEventListener("offline", callback);
    };
}
const getOnline = () => navigator.onLine;

/**
 * 모든 화면을 감싸는 키오스크 프레임.
 * - 무입력 타이머 + "계속 주문하시겠어요?" 오버레이 → 처음 화면 복귀
 * - 오프라인 안내 오버레이
 * - 브라우저 동작 제한(hardening)
 * 화면별 idle 설정은 useKioskIdle()로 조정한다.
 */
export default function KioskFrame() {
    const navigate = useNavigate();
    const location = useLocation();
    const [override, setOverride] = useState(null);
    const [offlineHint, setOfflineHint] = useState("");
    const online = useSyncExternalStore(subscribeOnline, getOnline, () => true);

    useEffect(() => installKioskHardening(), []);

    const resetToStart = useCallback(() => {
        navigate("/", { replace: true });
    }, [navigate]);

    const overrideRef = useRef(override);
    useEffect(() => {
        overrideRef.current = override;
    }, [override]);

    const handleExpire = useCallback(async () => {
        const custom = overrideRef.current?.onExpire;
        if (custom) {
            await custom();
        } else {
            resetToStart();
        }
    }, [resetToStart]);

    const { remaining, dismiss } = useIdleTimer({
        enabled: !override?.disabled,
        timeoutSeconds: override?.seconds ?? KIOSK_CONFIG.idleSeconds,
        countdownSeconds: KIOSK_CONFIG.idleCountdownSeconds,
        onExpire: handleExpire,
        resetKey: location.key,
    });

    const ctx = useMemo(() => ({ setIdleOverride: setOverride, resetToStart }), [resetToStart]);

    const recheckOnline = () => {
        setOfflineHint(navigator.onLine ? "" : "아직 네트워크에 연결되지 않았어요.");
    };

    return (
        <KioskContext.Provider value={ctx}>
            <Outlet />

            {remaining !== null && (
                <IdleOverlay
                    remaining={remaining}
                    onContinue={dismiss}
                    onReset={() => {
                        dismiss();
                        handleExpire();
                    }}
                />
            )}

            {!online && (
                <ErrorScreen
                    overlay
                    icon={WifiOff}
                    title="네트워크 연결이 끊어졌어요"
                    message={`연결이 복구되면 자동으로 계속됩니다.\n문제가 계속되면 직원에게 문의해 주세요.${offlineHint ? `\n\n${offlineHint}` : ""}`}
                    retryLabel="다시 시도"
                    onRetry={recheckOnline}
                />
            )}
        </KioskContext.Provider>
    );
}
