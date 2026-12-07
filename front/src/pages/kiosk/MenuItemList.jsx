import { Plus, Salad } from "lucide-react";
import { resolveAssetUrl, fallbackToPlaceholder } from "../../utils/assetUrl.js";
import { ICON, STROKE } from "../../component/ui/icon.js";

// 서버는 품절 메뉴도 available: false 로 내려준다. (active 필드는 구버전 호환용)
const isAvailable = (menu) => menu.available !== false && menu.active !== false;

export default function MenuItemList({ menus, onClickMenu }) {
    if (!menus.length) {
        return (
            <div className="flex flex-col items-center px-5 py-20 text-center text-sub">
                <Salad className="mb-4 size-16 text-faint" strokeWidth={1.8} aria-hidden="true" />
                <p className="text-lg font-semibold">해당 카테고리에 등록된 메뉴가 없어요.</p>
            </div>
        );
    }

    return (
        <div className="grid grid-cols-2 gap-3.5 px-5 pt-1 landscape:grid-cols-4">
            {menus.map((menu) => {
                const available = isAvailable(menu);
                return (
                    <button
                        key={menu.id}
                        type="button"
                        onClick={() => available && onClickMenu(menu)}
                        disabled={!available}
                        aria-disabled={!available}
                        className="relative flex flex-col rounded-card bg-white p-2.5 text-left shadow-card transition-transform duration-100 active:scale-[0.97] disabled:active:scale-100"
                    >
                        <img
                            src={resolveAssetUrl(menu.imageUrl)}
                            alt={menu.name}
                            onError={fallbackToPlaceholder}
                            className={`aspect-square w-full rounded-[1.125rem] object-cover ${available ? "" : "opacity-50 grayscale"}`}
                        />

                        {!available && (
                            <span className="absolute top-[32%] left-1/2 z-10 -translate-x-1/2 rounded-full bg-tomato px-5 py-2 text-lg font-extrabold text-white shadow-chip">
                                품절
                            </span>
                        )}

                        <span
                            className={`mx-1 mt-2.5 line-clamp-2 text-[1.0625rem] leading-snug font-bold ${available ? "text-ink" : "text-faint"}`}
                        >
                            {menu.name}
                        </span>
                        <span className="mx-1 mt-auto flex items-center justify-between pt-1">
                            <span className={`text-lg font-extrabold tabular-nums ${available ? "text-ink" : "text-faint"}`}>
                                {menu.price.toLocaleString()}원
                            </span>
                            {available && (
                                <span className="flex size-10 items-center justify-center rounded-xl bg-fresh text-white" aria-hidden="true">
                                    <Plus className={ICON.inline} strokeWidth={STROKE + 0.4} />
                                </span>
                            )}
                        </span>
                    </button>
                );
            })}
        </div>
    );
}
