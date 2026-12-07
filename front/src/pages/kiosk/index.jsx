import { useState, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { AlertCircle } from "lucide-react";
import { ICON, STROKE } from "../../component/ui/icon.js";
import CategoryList from "./CategoryList.jsx";
import MenuItemList from "./MenuItemList.jsx";
import OptionModal from "../../component/option/OptionModal.jsx";
import CartPanel from "./CartPanel.jsx";
import CartModal from "../../component/cart/CartModal.jsx";
import Header from "./Header.jsx";
import { getMenuList } from "../../config/api.jsx";
import useCart from "../../hooks/useCart";
import LoadingScreen from "../../component/common/LoadingScreen.jsx";
import ErrorScreen from "../../component/common/ErrorScreen.jsx";

export default function KioskPage() {
    const navigate = useNavigate();
    const [loadState, setLoadState] = useState("loading"); // loading | error | ready
    const [reloadKey, setReloadKey] = useState(0);
    const [categoryTree, setCategoryTree] = useState([]);
    const [selectedCategoryId, setSelectedCategoryId] = useState(null);
    const [selectedMenu, setSelectedMenu] = useState(null);
    const [isCartModalOpen, setIsCartModalOpen] = useState(false);

    /* Cart Hooks (화면을 벗어나면 장바구니도 함께 초기화된다) */
    const {
        cartItems,
        addToCart,
        updateItem,
        removeItem,
        removeMenu,
        updateOption,
    } = useCart();
    const [notice, setNotice] = useState("");

    // 서버가 MENU_UNAVAILABLE을 돌려주면: 해당 메뉴를 장바구니에서 빼고 메뉴를 새로 불러온다.
    const handleMenuUnavailable = (menuId) => {
        if (menuId !== undefined && menuId !== null) removeMenu(Number(menuId));
        setNotice("품절된 메뉴가 있어 장바구니에서 뺐어요. 다른 메뉴를 선택해 주세요.");
        setReloadKey((k) => k + 1);
    };

    /* API Call */
    useEffect(() => {
        let cancelled = false;
        async function fetchCategories() {
            setLoadState("loading");
            try {
                const list = await getMenuList();
                if (cancelled) return;
                const categories = Array.isArray(list) ? list : [];
                setCategoryTree(categories);
                setSelectedCategoryId(categories.length > 0 ? categories[0].id : null);
                setLoadState("ready");
            } catch (error) {
                if (cancelled) return;
                console.error("카테고리 로드 실패:", error);
                setLoadState("error");
            }
        }
        fetchCategories();
        return () => {
            cancelled = true;
        };
    }, [reloadKey]);

    const goHome = () => navigate("/", { replace: true });

    if (loadState === "loading") {
        return <LoadingScreen message="메뉴를 불러오고 있어요..." />;
    }

    if (loadState === "error") {
        return (
            <ErrorScreen
                title="메뉴를 불러오지 못했어요"
                message={"네트워크 또는 서버 상태를 확인해 주세요.\n잠시 후 다시 시도해 주세요."}
                retryLabel="다시 시도"
                onRetry={() => setReloadKey((k) => k + 1)}
                secondaryLabel="처음으로"
                onSecondary={goHome}
            />
        );
    }

    /* Render */
    const selectedCategory = categoryTree.find((cat) => cat.id === selectedCategoryId);
    const menus = selectedCategory?.menus ?? [];

    return (
        <div className="mx-auto min-h-screen max-w-[33.75rem] bg-canvas pb-36 text-ink landscape:max-w-none">
            <Header onHome={goHome} />

            <CategoryList
                categories={categoryTree}
                selectedId={selectedCategoryId}
                onSelect={setSelectedCategoryId}
            />

            {notice && (
                <div
                    role="alert"
                    className="mx-5 mb-3 flex items-center gap-3 rounded-2xl bg-tomato-soft py-2 pr-2 pl-4 text-base font-semibold text-tomato"
                >
                    <AlertCircle className={ICON.inline} strokeWidth={STROKE} aria-hidden="true" />
                    <span className="flex-1">{notice}</span>
                    <button
                        type="button"
                        onClick={() => setNotice("")}
                        className="h-11 rounded-xl bg-white px-4 text-base font-bold text-tomato active:scale-95"
                    >
                        닫기
                    </button>
                </div>
            )}

            <MenuItemList menus={menus} onClickMenu={(menu) => setSelectedMenu(menu)} />

            {selectedMenu && (
                <OptionModal
                    menu={selectedMenu}
                    onClose={() => setSelectedMenu(null)}
                    onAddToCart={addToCart}
                />
            )}

            <CartPanel
                cartItems={cartItems}
                onOpenModal={() => setIsCartModalOpen(true)}
                onMenuUnavailable={handleMenuUnavailable}
            />

            {isCartModalOpen && (
                <CartModal
                    cartItems={cartItems}
                    onClose={() => setIsCartModalOpen(false)}
                    onUpdateItem={updateItem}
                    onRemoveItem={removeItem}
                    onUpdateOption={updateOption}
                />
            )}
        </div>
    );
}
