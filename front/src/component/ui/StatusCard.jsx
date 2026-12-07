import { ICON, STROKE } from "./icon.js";

const TONES = {
    brand: "bg-brand-soft text-brand",
    fresh: "bg-fresh text-white",
    danger: "bg-tomato-soft text-tomato",
    warn: "bg-[#fef6d8] text-lemon-ink",
};

/** 상태 화면(완료/실패/오류/유휴/오프라인) 공용 카드: 아이콘 · 제목 · 설명 · 버튼 */
export default function StatusCard({ icon: Icon, tone = "brand", title, titleId, message, children, className = "" }) {
    return (
        <div
            className={`w-full max-w-[30rem] animate-pop-in rounded-sheet bg-white px-7 pt-9 pb-7 text-center text-ink shadow-modal ${className}`}
        >
            {Icon && (
                <div className={`mx-auto mb-5 flex size-24 items-center justify-center rounded-full ${TONES[tone] ?? TONES.brand}`}>
                    <Icon className={ICON.hero} strokeWidth={STROKE} aria-hidden="true" />
                </div>
            )}
            <h1 id={titleId} className="text-[1.75rem] leading-tight font-extrabold tracking-tight">
                {title}
            </h1>
            {message && <p className="mt-3 text-lg leading-relaxed whitespace-pre-line text-sub">{message}</p>}
            {children && <div className="mt-7">{children}</div>}
        </div>
    );
}
