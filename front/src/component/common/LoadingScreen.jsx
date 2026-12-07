import { Leaf } from "lucide-react";

export default function LoadingScreen({ message = "잠시만 기다려 주세요..." }) {
    return (
        <div
            role="status"
            aria-live="polite"
            className="flex min-h-screen flex-col items-center justify-center bg-canvas px-6 text-center"
        >
            <div className="relative mb-8 size-24">
                <div className="absolute inset-0 animate-spin rounded-full border-[0.4rem] border-brand-soft border-t-fresh" />
                <Leaf className="absolute inset-0 m-auto size-10 text-brand" strokeWidth={2.2} aria-hidden="true" />
            </div>
            <p className="text-2xl font-bold text-brand">{message}</p>
        </div>
    );
}
