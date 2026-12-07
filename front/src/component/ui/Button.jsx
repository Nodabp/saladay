const VARIANTS = {
    primary: "bg-brand text-white shadow-pop active:bg-brand-strong",
    fresh: "bg-fresh text-white shadow-pop active:bg-fresh-strong",
    secondary: "bg-white text-ink shadow-chip ring-1 ring-line active:bg-canvas",
    soft: "bg-brand-soft text-brand active:bg-[#d6eadc]",
    ghost: "bg-transparent text-sub active:bg-black/5",
    danger: "bg-tomato-soft text-tomato active:bg-[#f9d5d5]",
};

const SIZES = {
    md: "h-14 px-5 text-lg rounded-2xl gap-2",
    lg: "h-16 px-6 text-xl rounded-2xl gap-2.5",
};

/** 키오스크 공용 버튼. 누르면 살짝 작아지는 터치 피드백을 준다. */
export default function Button({
    variant = "primary",
    size = "lg",
    block = false,
    className = "",
    type = "button",
    children,
    ...rest
}) {
    return (
        <button
            type={type}
            className={`inline-flex items-center justify-center font-bold transition-transform duration-100 active:scale-[0.97]
                disabled:bg-muted disabled:text-white disabled:shadow-none disabled:ring-0 disabled:active:scale-100
                ${VARIANTS[variant] ?? VARIANTS.primary} ${SIZES[size] ?? SIZES.lg} ${block ? "w-full" : ""} ${className}`}
            {...rest}
        >
            {children}
        </button>
    );
}
