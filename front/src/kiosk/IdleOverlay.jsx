import { Hand } from "lucide-react";
import Button from "../component/ui/Button.jsx";
import CountdownRing from "../component/ui/CountdownRing.jsx";
import { KIOSK_CONFIG } from "./config.js";

export default function IdleOverlay({ remaining, onContinue, onReset }) {
    return (
        <div
            role="dialog"
            aria-modal="true"
            aria-labelledby="idle-title"
            onClick={onContinue}
            className="fixed inset-0 z-[2147483000] flex items-center justify-center bg-black/65 px-6"
        >
            <div
                onClick={(e) => e.stopPropagation()}
                className="w-full max-w-[30rem] animate-pop-in rounded-sheet bg-white px-7 pt-9 pb-7 text-center text-ink shadow-modal"
            >
                <CountdownRing
                    remaining={remaining}
                    total={KIOSK_CONFIG.idleCountdownSeconds}
                    className="mx-auto mb-5 size-28"
                    textClass="text-[2.5rem]"
                />
                <h2 id="idle-title" className="text-[1.75rem] font-extrabold tracking-tight">
                    계속 주문하시겠어요?
                </h2>
                <p className="mt-2 text-lg text-sub">입력이 없어 곧 처음 화면으로 돌아갑니다.</p>
                <div className="mt-7 flex flex-col gap-2.5">
                    <Button variant="primary" block onClick={onContinue}>
                        <Hand className="size-6" strokeWidth={2.4} aria-hidden="true" />
                        계속 주문하기
                    </Button>
                    <Button variant="secondary" block onClick={onReset}>
                        처음으로
                    </Button>
                </div>
            </div>
        </div>
    );
}
