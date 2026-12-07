import { Component } from "react";
import ErrorScreen from "./ErrorScreen.jsx";
import { KIOSK_CONFIG } from "../../kiosk/config.js";

const goToStart = () => window.location.replace("/");

/** 라우터 바깥까지 포함한 앱 최상위 오류 경계. */
export default class ErrorBoundary extends Component {
    state = { error: null };

    static getDerivedStateFromError(error) {
        return { error };
    }

    componentDidCatch(error, info) {
        console.error("앱 오류", error, info?.componentStack);
    }

    render() {
        if (this.state.error) {
            return (
                <ErrorScreen
                    title="화면을 표시할 수 없어요"
                    message={"일시적인 오류가 발생했습니다.\n처음 화면으로 돌아가 다시 주문해 주세요."}
                    retryLabel="처음으로 돌아가기"
                    onRetry={goToStart}
                    autoRetrySeconds={KIOSK_CONFIG.errorReturnSeconds}
                />
            );
        }
        return this.props.children;
    }
}
