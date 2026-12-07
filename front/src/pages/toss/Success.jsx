import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { confirmTossPayment, toApiError } from "../../config/api.jsx";
import { useKioskIdle } from "../../kiosk/kioskContext.js";
import { parseAmount, parseOrderId, toQuery } from "../../utils/orderParams.js";
import LoadingScreen from "../../component/common/LoadingScreen.jsx";
import ErrorScreen from "../../component/common/ErrorScreen.jsx";

export function SuccessPage() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const startedRef = useRef(false);
    const confirmingRef = useRef(false);
    const paramsRef = useRef(null);
    const [retryable, setRetryable] = useState(false);

    // 결제 승인 중에는 무입력 타이머로 화면을 떠나면 안 된다.
    useKioskIdle({ disabled: true });

    const goFail = useCallback((message, code, orderId) => {
        // source=confirm: 서버가 이미 결과를 알고 있으므로 Fail 화면에서 다시 보고하지 않는다.
        navigate(`/toss/fail${toQuery({ message, code, orderId, source: "confirm" })}`, { replace: true });
    }, [navigate]);

    // 서버 승인 호출. 서버가 멱등이므로 PAYMENT_GATEWAY_ERROR 때 같은 값으로 다시 호출해도 안전하다.
    const confirm = useCallback(async () => {
        if (confirmingRef.current || !paramsRef.current) return;
        confirmingRef.current = true;
        setRetryable(false);
        const { orderId, amount, paymentKey } = paramsRef.current;
        try {
            const result = await confirmTossPayment({ paymentKey, orderId, amount });
            const orderNumber = result?.orderNumber ?? orderId;
            navigate(`/toss/complete${toQuery({ orderNumber })}`, { replace: true });
        } catch (err) {
            const apiErr = toApiError(err);
            console.warn("결제 승인 실패", err);
            if (apiErr.code === "PAYMENT_GATEWAY_ERROR" || apiErr.status === 0) {
                // 통신 문제: 결과를 모르므로 재시도 버튼을 보여 준다.
                confirmingRef.current = false;
                setRetryable(true);
                return;
            }
            goFail(apiErr.message, apiErr.code ?? String(apiErr.status), orderId);
        }
    }, [navigate, goFail]);

    useEffect(() => {
        // 승인 요청은 한 번만 (재렌더/재마운트로 인한 중복 승인 방지)
        if (startedRef.current) return;
        startedRef.current = true;

        const orderId = parseOrderId(searchParams.get("orderId"));
        const amount = parseAmount(searchParams.get("amount"));
        const paymentKey = (searchParams.get("paymentKey") ?? "").trim();

        if (!orderId || !amount || !paymentKey) {
            goFail("결제 정보가 올바르지 않습니다.", "INVALID_PARAMS", orderId);
            return;
        }

        paramsRef.current = { orderId, amount, paymentKey };
        confirm();
    }, [searchParams, confirm, goFail]);

    if (retryable) {
        return (
            <ErrorScreen
                title="결제 확인이 지연되고 있어요"
                message={"결제 확인 중 통신 문제가 생겼어요.\n다시 확인해 주세요. 결제는 중복되지 않아요."}
                retryLabel="다시 확인"
                onRetry={confirm}
                secondaryLabel="처음으로"
                onSecondary={() => navigate("/", { replace: true })}
            />
        );
    }

    return <LoadingScreen message="결제를 확인하고 있어요. 잠시만 기다려 주세요..." />;
}
