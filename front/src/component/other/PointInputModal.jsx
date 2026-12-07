import { useRef, useState } from "react";
import { quoteOrder, toApiError } from "../../config/api.jsx";
import { cartToOrderItems } from "../../utils/orderParams.js";
import { AlertCircle, Coins } from "lucide-react";
import Button from "../ui/Button.jsx";
import Keypad from "../ui/Keypad.jsx";
import { Modal, ModalHeader } from "../ui/Modal.jsx";
import { STROKE } from "../ui/icon.js";

/**
 * member: { memberId, maskedPhone, availablePoints }
 * 사용 가능 여부는 서버(quote)가 판단한다. 클라이언트는 숫자 형식만 확인한다.
 */
export default function PointInputModal({ member, cartItems, onBack, onConfirm, onMenuUnavailable }) {
    const [pointInput, setPointInput] = useState("");
    const [error, setError] = useState("");
    const [busy, setBusy] = useState(false);
    const busyRef = useRef(false);

    const handleApply = async () => {
        if (busyRef.current) return;
        const pointValue = Number(pointInput);
        if (!Number.isInteger(pointValue) || pointValue < 0) {
            setError("사용할 포인트를 숫자로 입력해 주세요.");
            return;
        }

        busyRef.current = true;
        setBusy(true);
        setError("");
        try {
            const quote = await quoteOrder({
                memberId: member.memberId,
                pointsToUse: pointValue,
                items: cartToOrderItems(cartItems),
            });
            onConfirm(pointValue, quote);
        } catch (err) {
            const apiErr = toApiError(err);
            console.warn("포인트 적용 실패", err);
            if (apiErr.code === "MENU_UNAVAILABLE") {
                onMenuUnavailable?.(apiErr.data?.menuId);
                return;
            }
            setError(apiErr.message);
        } finally {
            busyRef.current = false;
            setBusy(false);
        }
    };

    const available = Number(member.availablePoints ?? 0);
    // 표시만 천 단위 쉼표. 값(pointInput)은 숫자 문자열 그대로.
    const shown = pointInput === "" ? "" : Number(pointInput).toLocaleString();

    return (
        <Modal labelledBy="point-title">
            <ModalHeader id="point-title" title="포인트 사용" subtitle={`회원 ${member.maskedPhone}`} />

            <div className="overflow-y-auto px-6 pb-6">
                <div className="flex items-center justify-between rounded-2xl bg-[#fef6d8] px-4 py-3 text-lemon-ink">
                    <span className="flex items-center gap-2 text-base font-semibold">
                        <Coins className="size-6 text-[#ca8a04]" strokeWidth={STROKE} aria-hidden="true" />
                        보유 포인트
                    </span>
                    <span className="text-xl font-extrabold tabular-nums">{available.toLocaleString()} P</span>
                </div>

                <div className="mt-4 flex h-[4.5rem] items-center gap-2 rounded-2xl border-2 border-brand bg-white px-5">
                    <input
                        type="text"
                        inputMode="numeric"
                        placeholder="0"
                        aria-label="사용할 포인트"
                        value={shown}
                        onChange={(e) => setPointInput(e.target.value.replace(/\D/g, "").slice(0, 9))}
                        className="w-full min-w-0 bg-transparent text-right text-[2rem] font-extrabold text-ink tabular-nums outline-none placeholder:text-muted"
                    />
                    <span className="text-2xl font-bold text-sub">P</span>
                </div>

                {error && (
                    <p role="alert" className="mt-3 flex items-center gap-2 text-base font-semibold text-tomato">
                        <AlertCircle className="size-5 shrink-0" strokeWidth={STROKE} aria-hidden="true" />
                        {error}
                    </p>
                )}

                <div className="mt-4">
                    <Keypad
                        disabled={busy}
                        onDigit={(d) => setPointInput((prev) => (prev + d).slice(0, 9))}
                        bottomLeft={{ label: "000", onPress: () => setPointInput((prev) => (prev + "000").slice(0, 9)) }}
                        bottomRight={{ label: "전체삭제", onPress: () => setPointInput(""), tone: "danger" }}
                    />
                </div>

                <div className="mt-5 grid grid-cols-[1fr_2fr] gap-2.5">
                    <Button variant="secondary" onClick={onBack} disabled={busy}>
                        뒤로
                    </Button>
                    <Button variant="primary" onClick={handleApply} disabled={busy}>
                        {busy ? "계산 중..." : "적용"}
                    </Button>
                </div>
            </div>
        </Modal>
    );
}
