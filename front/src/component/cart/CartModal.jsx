import { ShoppingCart, Trash2 } from "lucide-react";
import Button from "../ui/Button.jsx";
import Stepper from "../ui/Stepper.jsx";
import { Sheet, ModalHeader } from "../ui/Modal.jsx";
import { ICON, STROKE } from "../ui/icon.js";

export default function CartModal({ cartItems, onClose, onUpdateItem, onRemoveItem, onUpdateOption }) {
    const totalPrice = cartItems.reduce((sum, item) => sum + item.totalPrice, 0);

    return (
        <Sheet labelledBy="cart-title">
            <ModalHeader id="cart-title" title="장바구니" onClose={onClose} />

            <div className="flex-1 overflow-y-auto px-6 pb-2">
                {cartItems.length === 0 ? (
                    <div className="flex flex-col items-center py-14 text-center text-sub">
                        <ShoppingCart className="mb-4 size-16 text-faint" strokeWidth={1.8} aria-hidden="true" />
                        <p className="text-lg font-semibold">담긴 메뉴가 없어요.</p>
                    </div>
                ) : (
                    <ul className="space-y-3">
                        {cartItems.map((item, idx) => (
                            <li key={idx} className="rounded-card bg-canvas p-4">
                                <div className="flex items-start justify-between gap-3">
                                    <div className="min-w-0 flex-1">
                                        <div className="text-lg leading-snug font-bold">{item.name}</div>
                                        <div className="mt-0.5 text-lg font-extrabold text-brand tabular-nums">
                                            {item.totalPrice.toLocaleString()}원
                                        </div>
                                    </div>
                                    <button
                                        type="button"
                                        onClick={() => onRemoveItem(idx)}
                                        aria-label={`${item.name} 삭제`}
                                        className="flex size-12 items-center justify-center rounded-xl bg-white text-tomato shadow-chip active:scale-90"
                                    >
                                        <Trash2 className={ICON.inline} strokeWidth={STROKE - 0.2} aria-hidden="true" />
                                    </button>
                                </div>

                                {/* 옵션별 수량 조절 */}
                                {item.options.length > 0 && (
                                    <ul className="mt-3 space-y-1 rounded-2xl bg-white px-3 py-1">
                                        {item.options.map((opt, optIdx) => (
                                            <li key={optIdx} className="flex items-center justify-between gap-2 py-1.5">
                                                <span className="text-base text-sub">
                                                    {opt.name}
                                                    <span className="ml-1 text-sm">(+{opt.extraPrice.toLocaleString()}원)</span>
                                                </span>
                                                <Stepper
                                                    size="sm"
                                                    label={opt.name}
                                                    value={opt.quantity}
                                                    onDecrease={() => onUpdateOption(idx, optIdx, opt.quantity - 1)}
                                                    onIncrease={() => onUpdateOption(idx, optIdx, opt.quantity + 1)}
                                                />
                                            </li>
                                        ))}
                                    </ul>
                                )}

                                {/* 메뉴 수량 */}
                                <div className="mt-3 flex items-center justify-between">
                                    <span className="text-base font-semibold text-sub">수량</span>
                                    <Stepper
                                        label={item.name}
                                        value={item.quantity}
                                        onDecrease={() => onUpdateItem(idx, item.quantity - 1)}
                                        onIncrease={() => onUpdateItem(idx, item.quantity + 1)}
                                    />
                                </div>
                            </li>
                        ))}
                    </ul>
                )}
            </div>

            <div className="border-t border-line px-6 pt-4 pb-6">
                <div className="mb-4 flex items-baseline justify-between">
                    <span className="text-lg font-semibold text-sub">합계</span>
                    <span className="text-[1.75rem] font-extrabold tabular-nums">{totalPrice.toLocaleString()}원</span>
                </div>
                <Button variant="primary" block onClick={onClose}>
                    닫기
                </Button>
            </div>
        </Sheet>
    );
}
