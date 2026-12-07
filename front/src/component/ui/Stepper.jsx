import { Minus, Plus } from "lucide-react";
import { STROKE } from "./icon.js";

const SIZES = {
    md: { btn: "size-12 rounded-xl", icon: "size-6", num: "w-10 text-xl" },
    sm: { btn: "size-11 rounded-xl", icon: "size-5", num: "w-8 text-lg" },
};

/** − 수량 + 조절기 */
export default function Stepper({
    value,
    onDecrease,
    onIncrease,
    decreaseDisabled = false,
    increaseDisabled = false,
    size = "md",
    label = "수량",
}) {
    const s = SIZES[size] ?? SIZES.md;
    const btn = `flex items-center justify-center transition-transform active:scale-90 disabled:opacity-35 disabled:active:scale-100 ${s.btn}`;
    return (
        <div className="flex items-center gap-1">
            <button
                type="button"
                onClick={onDecrease}
                disabled={decreaseDisabled}
                aria-label={`${label} 줄이기`}
                className={`${btn} bg-brand-soft text-brand`}
            >
                <Minus className={s.icon} strokeWidth={STROKE + 0.4} aria-hidden="true" />
            </button>
            <span className={`text-center font-extrabold tabular-nums ${s.num}`} aria-live="polite">
                {value}
            </span>
            <button
                type="button"
                onClick={onIncrease}
                disabled={increaseDisabled}
                aria-label={`${label} 늘리기`}
                className={`${btn} bg-fresh text-white`}
            >
                <Plus className={s.icon} strokeWidth={STROKE + 0.4} aria-hidden="true" />
            </button>
        </div>
    );
}
