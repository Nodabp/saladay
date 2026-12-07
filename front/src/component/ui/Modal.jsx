import { X } from "lucide-react";
import { ICON, STROKE } from "./icon.js";

/** 화면 가운데 카드형 모달. 장바구니 바(z-40)보다 위(z-50). */
export function Modal({ children, labelledBy, className = "" }) {
    return (
        <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={labelledBy}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/55 px-5"
        >
            <div
                className={`flex max-h-[92vh] w-full max-w-[30rem] animate-pop-in flex-col overflow-hidden rounded-sheet bg-white text-ink shadow-modal ${className}`}
            >
                {children}
            </div>
        </div>
    );
}

/** 아래에서 올라오는 시트형 모달 (가로 화면에서는 가운데 카드). */
export function Sheet({ children, labelledBy }) {
    return (
        <div
            role="dialog"
            aria-modal="true"
            aria-labelledby={labelledBy}
            className="fixed inset-0 z-50 flex items-end justify-center bg-black/55 landscape:items-center landscape:px-5"
        >
            <div className="flex max-h-[90vh] w-full max-w-[33.75rem] animate-sheet-up flex-col overflow-hidden rounded-t-sheet bg-white text-ink shadow-modal landscape:max-w-[36rem] landscape:rounded-sheet">
                {children}
            </div>
        </div>
    );
}

/** 모달 머리: 제목 + (선택) 부제 + (선택) 닫기 버튼 */
export function ModalHeader({ id, title, subtitle, onClose, closeDisabled = false }) {
    return (
        <div className="flex items-start justify-between gap-3 px-6 pt-6 pb-3">
            <div>
                <h2 id={id} className="text-2xl font-extrabold tracking-tight">
                    {title}
                </h2>
                {subtitle && <p className="mt-1 text-base text-sub">{subtitle}</p>}
            </div>
            {onClose && <CloseButton onClick={onClose} disabled={closeDisabled} />}
        </div>
    );
}

export function CloseButton({ onClick, disabled = false, className = "" }) {
    return (
        <button
            type="button"
            onClick={onClick}
            disabled={disabled}
            aria-label="닫기"
            className={`flex size-12 items-center justify-center rounded-full bg-canvas text-ink transition-transform active:scale-90 disabled:opacity-40 ${className}`}
        >
            <X className={ICON.action} strokeWidth={STROKE} aria-hidden="true" />
        </button>
    );
}
