import { useRef, useState } from "react";
import { createOrder, identifyMember, quoteOrder, toApiError } from "../../config/api.jsx";
import { cartToOrderItems, toQuery } from "../../utils/orderParams.js";
import OrderConfirmModal from "./OrderConfirmModal.jsx";
import PointInputModal from "./PointInputModal.jsx";
import { AlertCircle, Coins, Delete, UserCheck } from "lucide-react";
import Button from "../ui/Button.jsx";
import Keypad from "../ui/Keypad.jsx";
import { Modal, ModalHeader } from "../ui/Modal.jsx";
import { ICON, STROKE } from "../ui/icon.js";

/** 표시용: 01012345678 → 010-1234-5678 (값은 숫자만 유지) */
function formatPhone(digits) {
    if (digits.length <= 3) return digits;
    if (digits.length <= 7) return `${digits.slice(0, 3)}-${digits.slice(3)}`;
    return `${digits.slice(0, 3)}-${digits.slice(3, 7)}-${digits.slice(7)}`;
}

export default function PhoneNumberModal({ onClose, cartItems, onMenuUnavailable }) {
    const [phone, setPhone] = useState("");
    const [error, setError] = useState("");
    // 회원 식별 결과: { memberId, maskedPhone, availablePoints, newMember } (비회원이면 null)
    const [member, setMember] = useState(null);
    const [pointsToUse, setPointsToUse] = useState(0);
    const [quote, setQuote] = useState(null);
    const [isConfirmOpen, setIsConfirmOpen] = useState(false);
    const [isPointModalOpen, setIsPointModalOpen] = useState(false);
    const [busy, setBusy] = useState(false);
    const [orderError, setOrderError] = useState("");
    // 상태 반영 전 연타를 막기 위한 동기 가드
    const busyRef = useRef(false);

    const runExclusive = async (fn) => {
        if (busyRef.current) return;
        busyRef.current = true;
        setBusy(true);
        let keepLocked = false;
        try {
            // fn이 true를 반환하면 (페이지 이동 중) 잠금을 유지한다.
            keepLocked = (await fn()) === true;
        } finally {
            if (!keepLocked) {
                busyRef.current = false;
                setBusy(false);
            }
        }
    };

    const buildRequest = (memberObj, points) => ({
        memberId: memberObj ? memberObj.memberId : null,
        pointsToUse: memberObj ? points : 0,
        items: cartToOrderItems(cartItems),
    });

    // 메뉴 품절: 상위에서 장바구니 정리 + 메뉴 새로고침. true면 처리했다는 뜻.
    const handleUnavailable = (apiErr) => {
        if (apiErr.code !== "MENU_UNAVAILABLE") return false;
        onMenuUnavailable?.(apiErr.data?.menuId);
        return true;
    };

    const handleLookup = () => runExclusive(async () => {
        setError("");
        if (!/^010\d{8}$/.test(phone)) {
            setError("휴대폰 번호를 올바르게 입력하세요. (010으로 시작하는 11자리)");
            return;
        }

        try {
            const res = await identifyMember(phone);
            setMember(res);
            setPointsToUse(0);
        } catch (err) {
            console.warn("회원 확인 실패", err);
            setError(toApiError(err).message);
        }
    });

    // 견적을 받아 주문 확인 창을 연다.
    const openConfirmWith = async (memberObj, points, setErr) => {
        try {
            const q = await quoteOrder(buildRequest(memberObj, points));
            setQuote(q);
            setOrderError("");
            setIsConfirmOpen(true);
        } catch (err) {
            console.warn("가격 조회 실패", err);
            const apiErr = toApiError(err);
            if (handleUnavailable(apiErr)) return;
            setErr(apiErr.message);
        }
    };

    const handleGuestCheckout = () => runExclusive(async () => {
        setError("");
        setMember(null);
        setPointsToUse(0);
        await openConfirmWith(null, 0, setError);
    });

    const handleDirectCheckout = () => runExclusive(async () => {
        setError("");
        await openConfirmWith(member, pointsToUse, setError);
    });

    const handleConfirmPayment = () => runExclusive(async () => {
        setOrderError("");
        try {
            const created = await createOrder(buildRequest(member, pointsToUse));
            const orderNumber = created.orderNumber;
            // 주문번호만 URL에 싣는다. 금액은 결제 화면에서 서버에서 다시 읽는다.
            const target = created.status === "PAID"
                ? `/toss/complete${toQuery({ orderNumber })}`
                : `/toss/checkout${toQuery({ orderNumber })}`;
            window.location.href = target;
            return true; // 페이지 이동 중에는 버튼 잠금 유지
        } catch (err) {
            console.warn("주문 생성에 실패했어요!", err);
            const apiErr = toApiError(err);
            if (handleUnavailable(apiErr)) return;
            setOrderError(apiErr.message);
        }
    });

    const formattedPhone = formatPhone(phone);
    const points = Number(member?.availablePoints ?? 0);

    return (
        <>
            <Modal labelledBy="phone-title">
                <ModalHeader
                    id="phone-title"
                    title="회원 / 비회원 결제"
                    subtitle={member ? "회원 확인이 끝났어요" : "휴대폰 번호를 입력하면 포인트가 적립돼요"}
                    onClose={onClose}
                    closeDisabled={busy}
                />

                <div className="overflow-y-auto px-6 pb-6">
                    {member ? (
                        <div className="rounded-card bg-brand-soft p-5 text-center">
                            <div className="mx-auto mb-3 flex size-14 items-center justify-center rounded-full bg-brand text-white">
                                <UserCheck className={ICON.action} strokeWidth={STROKE} aria-hidden="true" />
                            </div>
                            <p className="text-[1.75rem] font-extrabold tracking-wider tabular-nums">{member.maskedPhone}</p>
                            {member.newMember && (
                                <p className="mt-1 text-base font-semibold text-fresh">처음 오셨네요! 회원으로 등록되었어요.</p>
                            )}
                            <p className="mt-3 inline-flex items-center gap-2 rounded-full bg-white px-4 py-2 text-lg font-bold">
                                <Coins className="size-6 text-[#ca8a04]" strokeWidth={STROKE} aria-hidden="true" />
                                사용 가능 <span className="tabular-nums">{points.toLocaleString()}</span> P
                            </p>
                        </div>
                    ) : (
                        <input
                            type="text"
                            inputMode="numeric"
                            placeholder="010-0000-0000"
                            aria-label="휴대폰 번호"
                            value={formattedPhone}
                            onChange={(e) => setPhone(e.target.value.replace(/\D/g, "").slice(0, 11))}
                            className="h-[4.5rem] w-full rounded-2xl border-2 border-line bg-white px-4 text-center text-[2rem] font-extrabold tracking-wider text-ink tabular-nums outline-none placeholder:text-muted focus:border-brand"
                        />
                    )}

                    {error && (
                        <p role="alert" className="mt-3 flex items-center gap-2 text-base font-semibold text-tomato">
                            <AlertCircle className="size-5 shrink-0" strokeWidth={STROKE} aria-hidden="true" />
                            {error}
                        </p>
                    )}

                    {!member && (
                        <div className="mt-4">
                            <Keypad
                                disabled={busy}
                                onDigit={(d) => setPhone((prev) => (prev + d).slice(0, 11))}
                                bottomLeft={{ label: "전체삭제", onPress: () => setPhone(""), tone: "danger" }}
                                bottomRight={{
                                    label: <Delete className={ICON.action} strokeWidth={STROKE} aria-hidden="true" />,
                                    ariaLabel: "한 글자 지우기",
                                    onPress: () => setPhone((prev) => prev.slice(0, -1)),
                                }}
                            />
                        </div>
                    )}

                    {!member ? (
                        <div className="mt-5 flex flex-col gap-2.5">
                            <Button variant="primary" block onClick={handleLookup} disabled={busy}>
                                {busy ? "확인 중..." : "회원으로 결제"}
                            </Button>
                            <div className="grid grid-cols-2 gap-2.5">
                                <Button variant="secondary" onClick={handleGuestCheckout} disabled={busy}>
                                    비회원 결제
                                </Button>
                                <Button variant="ghost" onClick={onClose} disabled={busy}>
                                    취소
                                </Button>
                            </div>
                        </div>
                    ) : (
                        <div className="mt-5 flex flex-col gap-2.5">
                            <div className="grid grid-cols-2 gap-2.5">
                                <Button variant="soft" onClick={() => setIsPointModalOpen(true)} disabled={busy}>
                                    포인트 사용
                                </Button>
                                <Button variant="primary" onClick={handleDirectCheckout} disabled={busy}>
                                    {busy ? "확인 중..." : "바로 결제"}
                                </Button>
                            </div>
                            <Button variant="ghost" block onClick={onClose} disabled={busy}>
                                취소
                            </Button>
                        </div>
                    )}
                </div>
            </Modal>

            {isConfirmOpen && (
                <OrderConfirmModal
                    quote={quote}
                    submitting={busy}
                    error={orderError}
                    onConfirm={handleConfirmPayment}
                    onCancel={() => setIsConfirmOpen(false)}
                />
            )}

            {isPointModalOpen && member && (
                <PointInputModal
                    member={member}
                    cartItems={cartItems}
                    onBack={() => setIsPointModalOpen(false)}
                    onMenuUnavailable={onMenuUnavailable}
                    onConfirm={(points, newQuote) => {
                        setPointsToUse(points);
                        setQuote(newQuote);
                        setOrderError("");
                        setIsPointModalOpen(false);
                        setIsConfirmOpen(true);
                    }}
                />
            )}
        </>
    );
}
