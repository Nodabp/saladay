const DIGITS = [1, 2, 3, 4, 5, 6, 7, 8, 9];

/**
 * 3×4 숫자 키패드.
 * bottomLeft / bottomRight: { label, onPress, ariaLabel, tone } — 0 양옆 키
 */
export default function Keypad({ onDigit, bottomLeft, bottomRight, disabled = false }) {
    const key =
        "flex h-[4.5rem] items-center justify-center rounded-2xl text-[1.75rem] font-bold tabular-nums transition-transform duration-75 active:scale-95 disabled:opacity-40 disabled:active:scale-100";
    const side = (k) =>
        k && (
            <button
                type="button"
                disabled={disabled}
                onClick={k.onPress}
                aria-label={k.ariaLabel}
                className={`${key} !text-lg ${k.tone === "danger" ? "bg-tomato-soft text-tomato active:bg-[#f9d5d5]" : "bg-brand-soft text-brand active:bg-[#d6eadc]"}`}
            >
                {k.label}
            </button>
        );

    return (
        <div className="grid grid-cols-3 gap-2.5">
            {DIGITS.map((n) => (
                <button
                    key={n}
                    type="button"
                    disabled={disabled}
                    onClick={() => onDigit(String(n))}
                    className={`${key} bg-canvas text-ink active:bg-brand-soft`}
                >
                    {n}
                </button>
            ))}
            {side(bottomLeft) ?? <span />}
            <button
                type="button"
                disabled={disabled}
                onClick={() => onDigit("0")}
                className={`${key} bg-canvas text-ink active:bg-brand-soft`}
            >
                0
            </button>
            {side(bottomRight) ?? <span />}
        </div>
    );
}
