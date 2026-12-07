import { createBrowserRouter, Navigate } from "react-router-dom";
import KioskFrame from "../kiosk/KioskFrame.jsx";
import RouteError from "../component/common/RouteError.jsx";
import StartPage from "../pages/start/StartPage.jsx";
import KioskPage from "../pages/kiosk/index.jsx";
import { CheckoutPage } from "../pages/toss/Checkout.jsx";
import { SuccessPage } from "../pages/toss/Success.jsx";
import { FailPage } from "../pages/toss/Fail.jsx";
import { Complete } from "../pages/toss/Complete.jsx";

export const router = createBrowserRouter([
    {
        element: <KioskFrame />,
        errorElement: <RouteError />,
        children: [
            { path: "/", element: <StartPage /> },
            { path: "/menu", element: <KioskPage /> },
            // 경로 매칭은 대소문자를 구분하지 않으므로 기존 /toss/Checkout 링크도 동작한다.
            { path: "/toss/checkout", element: <CheckoutPage /> },
            { path: "/toss/success", element: <SuccessPage /> },
            { path: "/toss/fail", element: <FailPage /> },
            { path: "/toss/complete", element: <Complete /> },
            { path: "*", element: <Navigate to="/" replace /> },
        ],
    },
]);
