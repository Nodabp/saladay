/** 남은 초를 원형 링으로 보여 준다. */
export default function CountdownRing({ remaining, total, className = "size-24", textClass = "text-4xl", tone = "brand" }) {
    const r = 44;
    const c = 2 * Math.PI * r;
    const ratio = total > 0 ? Math.max(0, Math.min(1, remaining / total)) : 0;
    const stroke = tone === "white" ? "stroke-white" : "stroke-fresh";
    const track = tone === "white" ? "stroke-white/20" : "stroke-brand-soft";
    const text = tone === "white" ? "text-white" : "text-brand";
    return (
        <div className={`relative ${className}`} aria-live="assertive">
            <svg viewBox="0 0 100 100" className="size-full -rotate-90" aria-hidden="true">
                <circle cx="50" cy="50" r={r} fill="none" strokeWidth="8" className={track} />
                <circle
                    cx="50"
                    cy="50"
                    r={r}
                    fill="none"
                    strokeWidth="8"
                    strokeLinecap="round"
                    strokeDasharray={c}
                    strokeDashoffset={c * (1 - ratio)}
                    className={`${stroke} transition-[stroke-dashoffset] duration-1000 ease-linear`}
                />
            </svg>
            <span className={`absolute inset-0 flex items-center justify-center ${textClass} font-black tabular-nums ${text}`}>
                {remaining}
            </span>
        </div>
    );
}
