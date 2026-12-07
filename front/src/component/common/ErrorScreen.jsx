import { useEffect, useState } from "react";
import { TriangleAlert } from "lucide-react";
import Button from "../ui/Button.jsx";
import StatusCard from "../ui/StatusCard.jsx";

/**
 * 전체 화면 오류/오프라인 안내.
 * autoRetrySeconds를 주면 카운트다운 후 onRetry를 자동 호출한다.
 * icon: lucide 아이콘 (기본: 경고)
 */
export default function ErrorScreen({
    title = "일시적인 오류가 발생했어요",
    message = "잠시 후 다시 시도해 주세요. 문제가 계속되면 직원에게 문의해 주세요.",
    retryLabel = "다시 시도",
    onRetry,
    secondaryLabel,
    onSecondary,
    autoRetrySeconds,
    overlay = false,
    icon = TriangleAlert,
}) {
    const [left, setLeft] = useState(autoRetrySeconds ?? null);

    useEffect(() => {
        if (!autoRetrySeconds || !onRetry) return undefined;
        const startedAt = Date.now();
        const timer = setInterval(() => {
            const remaining = autoRetrySeconds - Math.floor((Date.now() - startedAt) / 1000);
            setLeft(Math.max(0, remaining));
            if (remaining <= 0) {
                clearInterval(timer);
                onRetry();
            }
        }, 500);
        return () => clearInterval(timer);
    }, [autoRetrySeconds, onRetry]);

    return (
        <div
            role="alert"
            className={`${overlay ? "fixed inset-0 z-[2147483000] bg-brand/95" : "min-h-screen bg-brand"} flex items-center justify-center px-6`}
        >
            <StatusCard icon={icon} tone="danger" title={title} message={message}>
                <div className="flex flex-col gap-2.5">
                    {onRetry && (
                        <Button variant="primary" block onClick={onRetry}>
                            {retryLabel}
                        </Button>
                    )}
                    {onSecondary && secondaryLabel && (
                        <Button variant="secondary" block onClick={onSecondary}>
                            {secondaryLabel}
                        </Button>
                    )}
                </div>
                {autoRetrySeconds && onRetry && left !== null && (
                    <p className="mt-5 text-base text-sub">
                        <span className="font-bold text-brand tabular-nums">{left}초</span> 후 자동으로 진행합니다.
                    </p>
                )}
            </StatusCard>
        </div>
    );
}
