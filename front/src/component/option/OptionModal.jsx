import { useState, useMemo } from "react";
import { resolveAssetUrl, fallbackToPlaceholder } from "../../utils/assetUrl.js";
import { Check } from "lucide-react";
import Button from "../ui/Button.jsx";
import Stepper from "../ui/Stepper.jsx";
import { Sheet, CloseButton } from "../ui/Modal.jsx";

const MAX_MENU_QUANTITY = 99;

const TYPE_LABELS = {
    SIZE: "사이즈",
};

const byDisplayOrder = (a, b) => (a.displayOrder ?? 0) - (b.displayOrder ?? 0);

/* 필수 옵션은 type별로 하나만 고르는 그룹, 나머지는 수량을 고르는 추가 옵션 */
function splitOptions(menuOptions) {
    const options = Array.isArray(menuOptions) ? [...menuOptions].sort(byDisplayOrder) : [];
    const requiredGroups = new Map();
    const extras = [];
    for (const opt of options) {
        if (opt.required) {
            const key = opt.type ?? "REQUIRED";
            if (!requiredGroups.has(key)) requiredGroups.set(key, []);
            requiredGroups.get(key).push(opt);
        } else {
            extras.push(opt);
        }
    }
    return { requiredGroups: [...requiredGroups.entries()], extras };
}

function initialChoices(requiredGroups) {
    const choices = {};
    for (const [type, opts] of requiredGroups) {
        const preset = opts.find((o) => o.default) ?? opts[0];
        if (preset) choices[type] = preset.id;
    }
    return choices;
}

export default function OptionModal({ menu, onClose, onAddToCart }) {
    const { requiredGroups, extras } = useMemo(() => splitOptions(menu.menuOptions), [menu]);
    const [choices, setChoices] = useState(() => initialChoices(requiredGroups));
    const [extraQty, setExtraQty] = useState({});
    const [quantity, setQuantity] = useState(1);

    const optionById = useMemo(
        () => new Map((menu.menuOptions ?? []).map((o) => [o.id, o])),
        [menu]
    );

    const selectedOptions = useMemo(() => {
        const list = [];
        for (const [, opts] of requiredGroups) {
            const chosen = opts.find((o) => Object.values(choices).includes(o.id));
            if (chosen) list.push({ opt: chosen, quantity: 1 });
        }
        for (const opt of extras) {
            const q = extraQty[opt.id] ?? 0;
            if (q > 0) list.push({ opt, quantity: q });
        }
        return list;
    }, [requiredGroups, extras, choices, extraQty]);

    const allRequiredChosen = requiredGroups.every(([type]) => optionById.has(choices[type]));

    const totalPrice = useMemo(() => {
        const optionPrice = selectedOptions.reduce(
            (sum, s) => sum + (s.opt.extraPrice || 0) * s.quantity,
            0
        );
        return (menu.price + optionPrice) * quantity;
    }, [menu, quantity, selectedOptions]);

    const changeExtra = (opt, delta) => {
        setExtraQty((prev) => {
            const max = opt.maxQuantity ?? 1;
            const next = Math.min(max, Math.max(0, (prev[opt.id] ?? 0) + delta));
            return { ...prev, [opt.id]: next };
        });
    };

    const handleSubmit = () => {
        if (!allRequiredChosen) return;
        onAddToCart({
            menuId: menu.id,
            name: menu.name,
            basePrice: menu.price,
            quantity,
            options: selectedOptions.map((s) => ({
                optionId: s.opt.id,
                quantity: s.quantity,
                extraPrice: s.opt.extraPrice || 0,
                name: s.opt.name || "",
            })),
            totalPrice,
        });
        onClose();
    };

    const missingGroup = requiredGroups.find(([type]) => !optionById.has(choices[type]));
    const missingLabel = missingGroup ? (TYPE_LABELS[missingGroup[0]] ?? "필수 옵션") : "";

    return (
        <Sheet labelledBy="option-title">
            <div className="flex-1 overflow-y-auto">
                {/* 메뉴 이미지 + 닫기 */}
                <div className="relative bg-brand-soft">
                    <img
                        src={resolveAssetUrl(menu.imageUrl)}
                        alt={menu.name}
                        onError={fallbackToPlaceholder}
                        className="aspect-[16/10] w-full object-cover"
                    />
                    <CloseButton onClick={onClose} className="absolute top-4 right-4 bg-white shadow-chip" />
                </div>

                <div className="px-6 pt-5 pb-4">
                    <h2 id="option-title" className="text-[1.75rem] leading-tight font-extrabold tracking-tight">
                        {menu.name}
                    </h2>
                    {menu.description && <p className="mt-1.5 text-base leading-relaxed text-sub">{menu.description}</p>}
                    <p className="mt-2 text-xl font-extrabold tabular-nums">{menu.price.toLocaleString()}원</p>
                </div>

                {/* 필수 옵션: 그룹마다 하나 선택 */}
                {requiredGroups.map(([type, opts]) => (
                    <section key={type} className="border-t-8 border-canvas px-6 py-5">
                        <h3 className="mb-3 flex items-center gap-2 text-xl font-bold">
                            {TYPE_LABELS[type] ?? "필수 선택"}
                            <span className="rounded-full bg-tomato-soft px-2.5 py-0.5 text-sm font-bold text-tomato">필수</span>
                        </h3>
                        <div className="grid grid-cols-2 gap-2.5">
                            {opts.map((opt) => {
                                const selected = choices[type] === opt.id;
                                return (
                                    <button
                                        key={opt.id}
                                        type="button"
                                        aria-pressed={selected}
                                        onClick={() => setChoices((prev) => ({ ...prev, [type]: opt.id }))}
                                        className={`flex min-h-[4.5rem] items-center gap-2.5 rounded-2xl border-2 px-4 py-3 text-left transition active:scale-[0.97] ${
                                            selected ? "border-brand bg-brand-soft text-brand" : "border-line bg-white text-ink"
                                        }`}
                                    >
                                        <span
                                            className={`flex size-7 shrink-0 items-center justify-center rounded-full ${
                                                selected ? "bg-brand text-white" : "border-2 border-muted"
                                            }`}
                                        >
                                            {selected && <Check className="size-5" strokeWidth={3} aria-hidden="true" />}
                                        </span>
                                        <span>
                                            <span className="block text-lg font-bold">{opt.name}</span>
                                            {opt.extraPrice > 0 && (
                                                <span className="block text-sm font-medium text-sub">
                                                    +{opt.extraPrice.toLocaleString()}원
                                                </span>
                                            )}
                                        </span>
                                    </button>
                                );
                            })}
                        </div>
                    </section>
                ))}

                {/* 추가 옵션: 최대 수량까지 */}
                {extras.length > 0 && (
                    <section className="border-t-8 border-canvas px-6 py-5">
                        <h3 className="mb-1 text-xl font-bold">추가 옵션</h3>
                        <ul className="divide-y divide-line">
                            {extras.map((opt) => {
                                const q = extraQty[opt.id] ?? 0;
                                const max = opt.maxQuantity ?? 1;
                                return (
                                    <li key={opt.id} className="flex items-center justify-between gap-3 py-3">
                                        <div>
                                            <div className="text-lg font-semibold">{opt.name}</div>
                                            <div className="text-sm text-sub">
                                                +{(opt.extraPrice ?? 0).toLocaleString()}원
                                                {max > 1 && ` · 최대 ${max}개`}
                                            </div>
                                        </div>
                                        <Stepper
                                            size="sm"
                                            label={opt.name}
                                            value={q}
                                            onDecrease={() => changeExtra(opt, -1)}
                                            onIncrease={() => changeExtra(opt, 1)}
                                            decreaseDisabled={q === 0}
                                            increaseDisabled={q >= max}
                                        />
                                    </li>
                                );
                            })}
                        </ul>
                    </section>
                )}
            </div>

            {/* 하단 고정: 수량 + 담기 */}
            <div className="border-t border-line bg-white px-6 pt-4 pb-6">
                {!allRequiredChosen && (
                    <p className="mb-2 text-center text-base font-semibold text-tomato">{missingLabel} 선택이 필요해요</p>
                )}
                <div className="flex items-center gap-4">
                    <Stepper
                        value={quantity}
                        onDecrease={() => setQuantity((q) => Math.max(1, q - 1))}
                        onIncrease={() => setQuantity((q) => Math.min(MAX_MENU_QUANTITY, q + 1))}
                        decreaseDisabled={quantity <= 1}
                        increaseDisabled={quantity >= MAX_MENU_QUANTITY}
                    />
                    <Button variant="primary" className="flex-1" onClick={handleSubmit} disabled={!allRequiredChosen}>
                        담기 · <span className="tabular-nums">{totalPrice.toLocaleString()}원</span>
                    </Button>
                </div>
            </div>
        </Sheet>
    );
}
