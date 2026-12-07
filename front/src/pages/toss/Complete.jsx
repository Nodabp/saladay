import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Check, House } from "lucide-react";
import Button from "../../component/ui/Button.jsx";
import CountdownRing from "../../component/ui/CountdownRing.jsx";
import { getOrder } from "../../config/api.jsx";
import { useKioskIdle } from "../../kiosk/kioskContext.js";
import { KIOSK_CONFIG } from "../../kiosk/config.js";
import { parseOrderId } from "../../utils/orderParams.js";

export function Complete() {
	const navigate = useNavigate();
	const [searchParams] = useSearchParams();
	const orderNumber = parseOrderId(searchParams.get("orderNumber"));
	const [pickupNumber, setPickupNumber] = useState(null);
	const [countdown, setCountdown] = useState(KIOSK_CONFIG.completeReturnSeconds);

	// 이 화면은 자체 카운트다운으로 복귀하므로 idle 타이머는 끈다.
	useKioskIdle({ disabled: true });

	// 픽업 번호는 서버 기준. 조회 실패 시 주문번호로 대체 표시한다.
	useEffect(() => {
		if (!orderNumber) return undefined;
		let cancelled = false;
		getOrder(orderNumber)
			.then((o) => {
				if (!cancelled && o?.pickupNumber !== undefined && o?.pickupNumber !== null) {
					setPickupNumber(o.pickupNumber);
				}
			})
			.catch((err) => console.warn("주문 조회 실패", err));
		return () => {
			cancelled = true;
		};
	}, [orderNumber]);

	useEffect(() => {
		const timer = setInterval(() => {
			setCountdown((prev) => Math.max(prev - 1, 0));
		}, 1000);
		return () => clearInterval(timer);
	}, []);

	useEffect(() => {
		if (countdown <= 0) navigate("/", { replace: true });
	}, [countdown, navigate]);

	const total = KIOSK_CONFIG.completeReturnSeconds;

	return (
		<div className="flex min-h-screen items-center justify-center bg-brand px-6">
			<div className="w-full max-w-[30rem] animate-pop-in rounded-sheet bg-white px-7 pt-9 pb-7 text-center text-ink shadow-modal">
				<div className="mx-auto mb-4 flex size-20 items-center justify-center rounded-full bg-fresh text-white">
					<Check className="size-12" strokeWidth={3} aria-hidden="true" />
				</div>
				<h1 className="text-[1.75rem] font-extrabold tracking-tight">주문이 완료되었어요</h1>
				<p className="mt-1 text-lg text-sub">번호를 부르면 카운터에서 받아 가세요</p>

				{pickupNumber !== null ? (
					<div className="mx-auto mt-6 flex size-56 flex-col items-center justify-center rounded-full bg-brand-soft">
						<p className="text-lg font-bold text-brand">주문번호</p>
						<p className="text-[6rem] leading-none font-black text-brand tabular-nums">{pickupNumber}</p>
					</div>
				) : (
					orderNumber && (
						<div className="mt-6 rounded-card bg-brand-soft px-6 py-6">
							<p className="mb-1 text-lg font-bold text-brand">주문번호</p>
							<p className="text-2xl font-black break-all text-brand tabular-nums">{orderNumber}</p>
						</div>
					)
				)}

				<p className="mt-6 text-xl font-semibold">이용해 주셔서 감사합니다.</p>

				<div className="mt-6 flex items-center gap-4">
					<CountdownRing remaining={countdown} total={total} className="size-16 shrink-0" textClass="text-2xl" />
					<Button variant="primary" className="flex-1" onClick={() => navigate("/", { replace: true })}>
						<House className="size-6" strokeWidth={2.4} aria-hidden="true" />
						처음으로
					</Button>
				</div>
				<p className="mt-3 text-base text-sub">{countdown}초 후 처음 화면으로 돌아갑니다.</p>
			</div>
		</div>
	);
}
