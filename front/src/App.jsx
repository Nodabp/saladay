import { RouterProvider } from "react-router-dom";
import { router } from "./config/router.jsx";
import ErrorBoundary from "./component/common/ErrorBoundary.jsx";

function App() {
    return (
        <ErrorBoundary>
            <RouterProvider router={router} />
        </ErrorBoundary>
    );
}
export default App;
