import { useMemo, useState } from "react";
import { ArrowRight, ShoppingCart } from "lucide-react";
import PhoneNumberModal from "../../component/other/PhoneNumberModal.jsx";
import { ICON, STROKE } from "../../component/ui/icon.js";

export default function CartPanel({ cartItems, onOpenModal, onMenuUnavailable }) {
    const [showPhoneModal, setShowPhoneModal] = useState(false);

    const totalCount = useMemo(
        () => cartItems.reduce((sum, item) => sum + item.quantity, 0),
        [cartItems]
    );
    const totalPrice = useMemo(
        () => cartItems.reduce((sum, item) => sum + item.totalPrice, 0),
        [cartItems]
    );
    const empty = totalCount === 0;

    return (
        <>
            {/* 장바구니 바 (z-40). 모달은 z-50으로 이 위에 뜬다. */}
            <div className="fixed inset-x-0 bottom-0 z-40 px-4 pb-4">
                <div className="mx-auto flex max-w-[33.75rem] items-center justify-between rounded-[1.625rem] bg-brand py-3 pr-3 pl-3 text-white shadow-float landscape:max-w-[60rem]">
                    {/* 장바구니 상세 열기 */}
                    <button
                        type="button"
                        onClick={onOpenModal}
                        className="flex items-center gap-3.5 rounded-2xl py-1 pr-3 pl-1 text-left active:bg-white/10"
                    >
                        <span className="relative flex size-14 items-center justify-center rounded-2xl bg-white/12">
                            <ShoppingCart className={ICON.bar} strokeWidth={STROKE - 0.2} aria-hidden="true" />
                            {!empty && (
                                <span className="absolute -top-1.5 -right-1.5 flex h-6 min-w-6 items-center justify-center rounded-full bg-lemon px-1.5 text-sm font-extrabold text-lemon-ink tabular-nums">
                                    {totalCount}
                                </span>
                            )}
                        </span>
                        <span>
                            <span className="block text-sm font-medium text-white/75">
                                {empty ? "메뉴를 골라 주세요" : `${totalCount}개 담김`}
                            </span>
                            <span className="block text-2xl font-extrabold tabular-nums">{totalPrice.toLocaleString()}원</span>
                        </span>
                    </button>

                    {/* 주문하기 */}
                    {!empty && (
                        <button
                            type="button"
                            onClick={() => setShowPhoneModal(true)}
                            className="flex h-16 items-center gap-2 rounded-[1.125rem] bg-white px-7 text-xl font-extrabold text-brand transition-transform active:scale-95"
                        >
                            주문하기
                            <ArrowRight className={ICON.inline} strokeWidth={STROKE + 0.2} aria-hidden="true" />
                        </button>
                    )}
                </div>
            </div>

            {/* 회원/비회원 결제 모달 */}
            {showPhoneModal && (
                <PhoneNumberModal
                    cartItems={cartItems}
                    onClose={() => setShowPhoneModal(false)}
                    onMenuUnavailable={(menuId) => {
                        setShowPhoneModal(false);
                        onMenuUnavailable?.(menuId);
                    }}
                />
            )}
        </>
    );
}
