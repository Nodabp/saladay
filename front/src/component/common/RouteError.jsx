import { isRouteErrorResponse, useRouteError } from "react-router-dom";
import ErrorScreen from "./ErrorScreen.jsx";
import { KIOSK_CONFIG } from "../../kiosk/config.js";

const goToStart = () => window.location.replace("/");

/** 라우트 렌더링 오류 화면 (router errorElement). */
export default function RouteError() {
    const error = useRouteError();
    console.error("라우트 오류", error);

    const notFound = isRouteErrorResponse(error) && error.status === 404;

    return (
        <ErrorScreen
            title={notFound ? "페이지를 찾을 수 없어요" : "화면을 표시할 수 없어요"}
            message={"처음 화면으로 돌아가 다시 주문해 주세요."}
            retryLabel="처음으로 돌아가기"
            onRetry={goToStart}
            autoRetrySeconds={KIOSK_CONFIG.errorReturnSeconds}
        />
    );
}
