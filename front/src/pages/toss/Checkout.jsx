import { loadTossPayments } from "@tosspayments/tosspayments-sdk";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { AlertCircle, Check, ChevronRight, CreditCard, LoaderCircle } from "lucide-react";
import Button from "../../component/ui/Button.jsx";
import { cancelOrder, getOrder, toApiError } from "../../config/api.jsx";
import { useKioskIdle } from "../../kiosk/kioskContext.js";
import { KIOSK_CONFIG } from "../../kiosk/config.js";
import { parseOrderId } from "../../utils/orderParams.js";
import ErrorScreen from "../../component/common/ErrorScreen.jsx";
import LoadingScreen from "../../component/common/LoadingScreen.jsx";

const clientKey = import.meta.env.VITE_TOSS_CLIENTKEY;
const customerKey = import.meta.env.VITE_TOSS_CUSTOMERKEY;

const STEPS = ["메뉴 선택", "주문 확인", "결제"];

export function CheckoutPage() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();

    // URL에는 주문번호만 신뢰한다. 금액/주문명은 서버에서 읽는다.
    const orderNumber = useMemo(() => parseOrderId(searchParams.get("orderNumber")), [searchParams]);

    const [order, setOrder] = useState(null); // 서버 주문 { payableAmount, orderName, status, ... }
    const [orderState, setOrderState] = useState("loading"); // loading | ready | error
    const [orderErrorMessage, setOrderErrorMessage] = useState("");
    const [widgetState, setWidgetState] = useState("loading"); // loading | ready | error
    const [widgets, setWidgets] = useState(null);
    const [busy, setBusy] = useState(null); // null | "paying" | "cancelling"
    const [message, setMessage] = useState("");
    const busyRef = useRef(false);

    // 무입력 시: 결제 화면은 더 긴 타임아웃, 만료 시 주문 취소 후 처음 화면으로.
    // 위젯/결제창 레이어를 확실히 걷어내기 위해 전체 새로고침으로 복귀한다.
    const handleIdleExpire = useCallback(async () => {
        if (orderNumber) {
            try {
                await cancelOrder(orderNumber);
            } catch (err) {
                console.warn("무입력 주문 취소 실패", err);
            }
        }
        window.location.replace("/");
    }, [orderNumber]);

    useKioskIdle({
        seconds: KIOSK_CONFIG.checkoutIdleSeconds,
        onExpire: handleIdleExpire,
    });

    // 서버에서 주문 조회
    useEffect(() => {
        if (!orderNumber) return undefined;
        let cancelled = false;
        (async () => {
            try {
                const o = await getOrder(orderNumber);
                if (cancelled) return;
                if (o.status !== "CREATED") {
                    setOrderErrorMessage("이미 처리되었거나 결제할 수 없는 주문이에요.\n처음부터 다시 주문해 주세요.");
                    setOrderState("error");
                    return;
                }
                if (!Number.isSafeInteger(o.payableAmount) || o.payableAmount <= 0) {
                    setOrderErrorMessage("결제 금액을 확인할 수 없어요.\n처음부터 다시 주문해 주세요.");
                    setOrderState("error");
                    return;
                }
                setOrder(o);
                setOrderState("ready");
            } catch (err) {
                console.warn("주문 조회 실패", err);
                if (cancelled) return;
                setOrderErrorMessage(`${toApiError(err).message}\n처음부터 다시 주문해 주세요.`);
                setOrderState("error");
            }
        })();
        return () => {
            cancelled = true;
        };
    }, [orderNumber]);

    const amountValue = order?.payableAmount ?? null;

    // TossPayments 위젯 초기화 + 결제 UI 렌더링
    useEffect(() => {
        if (orderState !== "ready" || amountValue === null) return undefined;
        let cancelled = false;

        async function initWidgets() {
            try {
                if (!clientKey || !customerKey) {
                    throw new Error("결제 설정(VITE_TOSS_CLIENTKEY / VITE_TOSS_CUSTOMERKEY)이 없습니다.");
                }
                const tossPayments = await loadTossPayments(clientKey);
                if (cancelled) return;
                const w = tossPayments.widgets({ customerKey });
                await w.setAmount({ currency: "KRW", value: amountValue });
                await Promise.all([
                    w.renderPaymentMethods({ selector: "#payment-method", variantKey: "DEFAULT" }),
                    w.renderAgreement({ selector: "#agreement", variantKey: "AGREEMENT" }),
                ]);
                if (cancelled) return;
                setWidgets(w);
                setWidgetState("ready");
            } catch (error) {
                console.error("결제 위젯 초기화 실패", error);
                if (!cancelled) setWidgetState("error");
            }
        }

        initWidgets();
        return () => {
            cancelled = true;
        };
    }, [orderState, amountValue]);

    // 주문 취소 처리
    const handleCancel = async () => {
        if (busyRef.current) return;
        busyRef.current = true;
        setBusy("cancelling");
        setMessage("");
        try {
            await cancelOrder(orderNumber);
            navigate("/", { replace: true });
        } catch (err) {
            console.error(err);
            setMessage(toApiError(err).message);
            busyRef.current = false;
            setBusy(null);
        }
    };

    // 결제 요청 처리
    const handlePayment = async () => {
        if (busyRef.current || !widgets || !order) return;
        busyRef.current = true;
        setBusy("paying");
        setMessage("");
        try {
            await widgets.requestPayment({
                orderId: orderNumber,
                orderName: order.orderName || "샐러데이 주문",
                successUrl: `${window.location.origin}/toss/success`,
                failUrl: `${window.location.origin}/toss/fail`,
            });
            // 리다이렉트 방식이면 여기까지 오지 않는다.
        } catch (error) {
            console.error(error);
            if (error?.code !== "USER_CANCEL") {
                setMessage("결제를 진행하지 못했습니다. 다시 시도해 주세요.");
            }
            busyRef.current = false;
            setBusy(null);
        }
    };

    if (!orderNumber) {
        return (
            <ErrorScreen
                title="주문 정보를 확인할 수 없어요"
                message={"주문 번호가 올바르지 않습니다.\n처음부터 다시 주문해 주세요."}
                retryLabel="처음으로"
                onRetry={() => navigate("/", { replace: true })}
                autoRetrySeconds={KIOSK_CONFIG.errorReturnSeconds}
            />
        );
    }

    if (orderState === "loading") {
        return <LoadingScreen message="주문 정보를 확인하고 있어요..." />;
    }

    if (orderState === "error") {
        return (
            <ErrorScreen
                title="결제를 진행할 수 없어요"
                message={orderErrorMessage}
                retryLabel="처음으로"
                onRetry={() => navigate("/", { replace: true })}
                autoRetrySeconds={KIOSK_CONFIG.errorReturnSeconds}
            />
        );
    }

    if (widgetState === "error") {
        return (
            <ErrorScreen
                title="결제 화면을 불러오지 못했어요"
                message={"잠시 후 다시 시도하거나 주문을 취소해 주세요."}
                retryLabel="다시 시도"
                onRetry={() => window.location.reload()}
                secondaryLabel={busy === "cancelling" ? "취소 중..." : "주문 취소"}
                onSecondary={handleCancel}
            />
        );
    }

    const ready = widgetState === "ready" && busy === null;

    return (
        <div className="flex min-h-screen flex-col bg-canvas text-ink">
            {/* 진행 단계 */}
            <header className="px-5 pt-6">
                <ol className="flex items-center justify-center gap-2 text-base font-bold" aria-label="주문 단계">
                    {STEPS.map((step, i) => {
                        const current = i === STEPS.length - 1;
                        return (
                            <li key={step} className="flex items-center gap-2">
                                <span
                                    className={`flex size-8 items-center justify-center rounded-full text-sm ${
                                        current ? "bg-brand text-white" : "bg-fresh text-white"
                                    }`}
                                >
                                    {current ? i + 1 : <Check className="size-5" strokeWidth={3} aria-hidden="true" />}
                                </span>
                                <span className={current ? "text-brand" : "text-sub"}>{step}</span>
                                {!current && <ChevronRight className="size-5 text-faint" strokeWidth={2.4} aria-hidden="true" />}
                            </li>
                        );
                    })}
                </ol>
            </header>

            <main className="mx-auto w-full max-w-[33.75rem] flex-1 px-5 pt-5 pb-6">
                {/* 결제 금액 */}
                <section className="rounded-card bg-brand px-6 py-5 text-white shadow-float">
                    <p className="flex items-center gap-2 text-base font-semibold text-white/75">
                        <CreditCard className="size-5" strokeWidth={2.4} aria-hidden="true" />
                        결제할 금액
                    </p>
                    <p className="mt-1 text-[2.5rem] leading-tight font-black tabular-nums">{amountValue.toLocaleString()}원</p>
                    <p className="mt-1 truncate text-base text-white/80">{order.orderName}</p>
                </section>

                {/* 토스 결제 위젯 */}
                <section className="mt-4 rounded-card bg-white px-2 py-3 shadow-card">
                    {widgetState === "loading" && (
                        <p className="flex items-center justify-center gap-2 py-8 text-lg text-sub">
                            <LoaderCircle className="size-6 animate-spin text-fresh" strokeWidth={2.4} aria-hidden="true" />
                            결제 수단을 불러오고 있어요...
                        </p>
                    )}

                    {/* 결제 UI */}
                    <div id="payment-method"></div>

                    {/* 이용약관 UI */}
                    <div id="agreement"></div>
                </section>

                {message && (
                    <p role="alert" className="mt-4 flex items-center justify-center gap-2 text-lg font-semibold text-tomato">
                        <AlertCircle className="size-6 shrink-0" strokeWidth={2.4} aria-hidden="true" />
                        {message}
                    </p>
                )}
            </main>

            {/* 하단 버튼 */}
            <footer className="sticky bottom-0 bg-canvas/95 px-5 pt-3 pb-5">
                <div className="mx-auto grid max-w-[33.75rem] grid-cols-[1fr_2fr] gap-2.5">
                    <Button variant="secondary" disabled={busy !== null} onClick={handleCancel}>
                        {busy === "cancelling" ? "취소 중..." : "주문 취소"}
                    </Button>
                    <Button variant="primary" disabled={!ready} onClick={handlePayment}>
                        {busy === "paying" ? "결제 진행 중..." : `${amountValue.toLocaleString()}원 결제하기`}
                    </Button>
                </div>
            </footer>
        </div>
    );
}
