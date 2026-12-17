export const API_BASE = '/mysterycity/api';

export class ApiError extends Error {
    status: number;
    code: string;

    constructor(status: number, code: string, message?: string) {
        super(message || code);
        this.status = status;
        this.code = code;
    }
}

export async function apiFetch<T>(
    path: string,
    options: RequestInit = {}
): Promise<T> {
    const headers = new Headers(options.headers || {});
    if (options.body && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
    }

    const res = await fetch(`${API_BASE}${path}`, {
        ...options,
        headers,
        credentials: 'include',
    });

    if (res.status === 204) {
        return undefined as T;
    }

    const text = await res.text();
    let data: unknown = null;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        data = text;
    }

    if (!res.ok) {
        const obj = data && typeof data === 'object' ? (data as Record<string, unknown>) : null;
        const code = String(obj?.erreur || obj?.error || `HTTP_${res.status}`);
        const msg = String(obj?.message || code);
        throw new ApiError(res.status, code, msg);
    }

    return data as T;
}

export function getWsUrl(path: string): string {
    const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${proto}//${window.location.host}/mysterycity${path}`;
}