import { ChevronLeft } from "lucide-react";
import { ICON, STROKE } from "../../component/ui/icon.js";

export default function Header({ onHome }) {
    return (
        <header className="px-5 pt-5">
            <div className="flex items-center justify-between">
                {onHome ? (
                    <button
                        type="button"
                        onClick={onHome}
                        className="flex h-12 items-center gap-1 rounded-full bg-white pr-5 pl-3 text-base font-semibold text-ink shadow-chip transition-transform active:scale-95"
                    >
                        <ChevronLeft className={ICON.inline} strokeWidth={STROKE} aria-hidden="true" />
                        처음으로
                    </button>
                ) : (
                    <span />
                )}
                <div className="flex items-center gap-2">
                    <img src="/img/logo.png" alt="" className="size-10 rounded-xl" />
                    <span className="text-2xl font-black tracking-wide text-brand">SALADAY</span>
                </div>
            </div>
            <h1 className="mt-5 text-[1.75rem] leading-snug font-extrabold tracking-tight">
                오늘은 어떤
                <br />
                <span className="text-fresh">신선함</span>을 담아볼까요?
            </h1>
        </header>
    );
}
