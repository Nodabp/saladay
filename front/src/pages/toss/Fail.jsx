import { useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { CircleX, House } from "lucide-react";
import Button from "../../component/ui/Button.jsx";
import CountdownRing from "../../component/ui/CountdownRing.jsx";
import StatusCard from "../../component/ui/StatusCard.jsx";
import { reportTossFail } from "../../config/api.jsx";
import { useKioskIdle } from "../../kiosk/kioskContext.js";
import { KIOSK_CONFIG } from "../../kiosk/config.js";
import { parseOrderId } from "../../utils/orderParams.js";

export function FailPage() {
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();
    const [countdown, setCountdown] = useState(KIOSK_CONFIG.completeReturnSeconds);
    const reportedRef = useRef(false);

    // 자체 카운트다운으로 복귀하므로 idle 타이머는 끈다.
    useKioskIdle({ disabled: true });

    const reason = (searchParams.get("message") || "").slice(0, 200);
    const code = (searchParams.get("code") || "").slice(0, 64);

    // 토스 failUrl로 들어온 경우 한 번만 서버에 실패를 알린다(오류는 무시).
    // 승인 단계에서 넘어온 경우(source=confirm)는 서버가 이미 알고 있으므로 보고하지 않는다.
    useEffect(() => {
        if (reportedRef.current) return;
        reportedRef.current = true;
        if (searchParams.get("source") === "confirm") return;
        const orderId = parseOrderId(searchParams.get("orderId"));
        if (!orderId) return;
        reportTossFail({ orderId, code, message: reason }).catch((err) => {
            console.warn("결제 실패 보고 실패", err);
        });
    }, [searchParams, code, reason]);

    useEffect(() => {
        const timer = setInterval(() => {
            setCountdown((prev) => Math.max(prev - 1, 0));
        }, 1000);
        return () => clearInterval(timer);
    }, []);

    useEffect(() => {
        if (countdown <= 0) navigate("/", { replace: true });
    }, [countdown, navigate]);

    return (
        <div className="flex min-h-screen items-center justify-center bg-brand px-6">
            <StatusCard icon={CircleX} tone="danger" title="주문 실패" message="결제가 완료되지 않았어요. 다시 주문을 시도해 주세요.">
                {(reason || code) && (
                    <p className="-mt-2 mb-6 rounded-2xl bg-canvas px-4 py-3 text-base break-all text-sub">
                        {reason}
                        {code && ` (${code})`}
                    </p>
                )}
                <div className="flex items-center gap-4">
                    <CountdownRing
                        remaining={countdown}
                        total={KIOSK_CONFIG.completeReturnSeconds}
                        className="size-16 shrink-0"
                        textClass="text-2xl"
                    />
                    <Button variant="primary" className="flex-1" onClick={() => navigate("/", { replace: true })}>
                        <House className="size-6" strokeWidth={2.4} aria-hidden="true" />
                        처음으로
                    </Button>
                </div>
                <p className="mt-3 text-base text-sub">{countdown}초 후 처음 화면으로 돌아갑니다.</p>
            </StatusCard>
        </div>
    );
}
