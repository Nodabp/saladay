import { useNavigate } from "react-router-dom";
import { Carrot, Leaf, Pointer, Salad, Sprout } from "lucide-react";
import { useKioskIdle } from "../../kiosk/kioskContext.js";
import { requestFullscreenBestEffort } from "../../kiosk/hardening.js";

/** 대기(어트랙트) 화면: 터치하면 메뉴로 이동한다. */
export default function StartPage() {
    const navigate = useNavigate();
    useKioskIdle({ disabled: true });

    const start = () => {
        requestFullscreenBestEffort();
        navigate("/menu");
    };

    return (
        <button
            type="button"
            onClick={start}
            aria-label="터치하여 주문 시작"
            className="relative flex h-screen w-full flex-col items-center justify-center overflow-hidden bg-brand px-6 text-white"
        >
            <span className="absolute inset-0 text-white/[0.07]" aria-hidden="true">
                <Leaf className="absolute top-[8%] left-[8%] size-24 -rotate-12" strokeWidth={1.6} />
                <Carrot className="absolute top-[16%] right-[10%] size-20 rotate-12" strokeWidth={1.6} />
                <Sprout className="absolute top-[44%] left-[4%] size-16 rotate-6" strokeWidth={1.6} />
                <Salad className="absolute right-[6%] bottom-[30%] size-24 -rotate-6" strokeWidth={1.6} />
                <Leaf className="absolute bottom-[10%] left-[14%] size-20 rotate-45" strokeWidth={1.6} />
            </span>
            <div className="absolute -top-[20%] -right-[30%] size-[30rem] rounded-full bg-fresh/25 blur-3xl" aria-hidden="true" />

            <img src="/img/logo.png" alt="" className="relative mb-8 size-36 rounded-[2.25rem] shadow-float" />
            <p className="relative mb-2 text-lg font-semibold tracking-[0.3em] text-white/70">FRESH SALAD</p>
            <h1 className="relative text-6xl font-black tracking-wider">SALADAY</h1>
            <p className="relative mt-4 text-xl font-medium text-white/80">오늘도 신선하게, 한 그릇 가득</p>

            <span className="relative mt-20 flex animate-breathe items-center gap-3 rounded-full bg-white px-10 py-6 text-[1.75rem] font-extrabold text-brand shadow-float">
                <Pointer className="size-9" strokeWidth={2.4} aria-hidden="true" />
                터치하여 주문 시작
            </span>
        </button>
    );
}
