export const PLACEHOLDER_IMAGE = "/img/placeholder.png";

const apiHost = (import.meta.env.VITE_API_SERVER_HOST ?? "").replace(/\/+$/, "");

/* 서버가 주는 "/files/..." 경로는 API 서버 기준이므로 API 주소를 붙인다. */
export function resolveAssetUrl(path) {
    if (!path) return PLACEHOLDER_IMAGE;
    if (/^https?:\/\//.test(path)) return path;
    return `${apiHost}${path.startsWith("/") ? "" : "/"}${path}`;
}

/* 이미지가 없거나 깨지면 기본 이미지로 한 번만 바꾼다. */
export function fallbackToPlaceholder(event) {
    const img = event.currentTarget;
    img.onerror = null;
    img.src = PLACEHOLDER_IMAGE;
}
