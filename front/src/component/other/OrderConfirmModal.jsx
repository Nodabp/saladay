import { AlertCircle, ReceiptText } from "lucide-react";
import Button from "../ui/Button.jsx";
import { Modal, ModalHeader } from "../ui/Modal.jsx";
import { STROKE } from "../ui/icon.js";

const won = (n) => `${Number(n ?? 0).toLocaleString()}원`;

/** quote: POST /api/orders/quote 응답. 모든 금액은 서버가 계산한 값이다. */
export default function OrderConfirmModal({
    quote,
    onConfirm,
    onCancel,
    submitting = false,
    error = "",
}) {
    const lines = Array.isArray(quote?.lines) ? quote.lines : [];
    const discountAmount = Number(quote?.discountAmount ?? 0);
    const pointsUsed = Number(quote?.pointsUsed ?? 0);

    return (
        <Modal labelledBy="confirm-title">
            <ModalHeader id="confirm-title" title="주문 확인" subtitle="주문 내역과 결제 금액을 확인해 주세요" />

            <div className="flex-1 overflow-y-auto px-6">
                <div className="rounded-card bg-canvas px-5 py-4">
                    <div className="mb-2 flex items-center gap-2 text-base font-bold text-sub">
                        <ReceiptText className="size-5" strokeWidth={STROKE} aria-hidden="true" />
                        주문 내역
                    </div>
                    <ul className="divide-y divide-dashed divide-muted">
                        {lines.map((line, idx) => (
                            <li key={idx} className="py-3">
                                <div className="flex justify-between gap-3 text-lg font-bold">
                                    <span>
                                        {line.menuName} <span className="font-semibold text-sub">× {line.quantity}</span>
                                    </span>
                                    <span className="shrink-0 tabular-nums">{won(line.lineTotal)}</span>
                                </div>
                                {(line.options ?? []).length > 0 && (
                                    <ul className="mt-1 space-y-0.5 pl-1 text-base text-sub">
                                        {line.options.map((opt, optIdx) => (
                                            <li key={optIdx}>
                                                └ {opt.name} × {opt.quantity}
                                                {opt.extraPrice > 0 && ` (+${won(opt.extraPrice * opt.quantity)})`}
                                            </li>
                                        ))}
                                    </ul>
                                )}
                                {(line.discounts ?? []).length > 0 && (
                                    <ul className="mt-1 pl-1 text-sm font-semibold text-fresh">
                                        {line.discounts.map((d, i) => (
                                            <li key={i}>- {d.name}: {won(d.amount)} 할인</li>
                                        ))}
                                    </ul>
                                )}
                            </li>
                        ))}
                    </ul>
                </div>

                <dl className="mt-4 space-y-1.5 px-1 text-lg">
                    <div className="flex justify-between text-sub">
                        <dt>상품 금액</dt>
                        <dd className="tabular-nums">{won(quote?.subtotalAmount)}</dd>
                    </div>
                    {discountAmount > 0 && (
                        <div className="flex justify-between font-semibold text-fresh">
                            <dt>할인</dt>
                            <dd className="tabular-nums">-{won(discountAmount)}</dd>
                        </div>
                    )}
                    {pointsUsed > 0 && (
                        <div className="flex justify-between font-semibold text-fresh">
                            <dt>포인트 사용</dt>
                            <dd className="tabular-nums">-{Number(pointsUsed).toLocaleString()}P</dd>
                        </div>
                    )}
                </dl>
            </div>

            <div className="mt-4 border-t border-line px-6 pt-4 pb-6">
                <div className="mb-4 flex items-baseline justify-between">
                    <span className="text-xl font-bold">총 결제 금액</span>
                    <span className="text-[2rem] font-black text-brand tabular-nums">{won(quote?.payableAmount)}</span>
                </div>

                {error && (
                    <p role="alert" className="mb-3 flex items-center justify-center gap-2 text-base font-semibold text-tomato">
                        <AlertCircle className="size-5 shrink-0" strokeWidth={STROKE} aria-hidden="true" />
                        {error}
                    </p>
                )}
                <div className="grid grid-cols-[1fr_2fr] gap-2.5">
                    <Button variant="secondary" onClick={onCancel} disabled={submitting}>
                        취소
                    </Button>
                    <Button variant="primary" onClick={onConfirm} disabled={submitting}>
                        {submitting ? "처리 중..." : "결제 진행"}
                    </Button>
                </div>
            </div>
        </Modal>
    );
}
