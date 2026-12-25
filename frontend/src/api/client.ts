const RAW_BASE = (import.meta.env.VITE_API_BASE as string | undefined)?.trim();
const API_BASE = RAW_BASE
    ? RAW_BASE.replace(/\/+$/, '')
    : '/mysterycity/api';

export class ApiError extends Error {
    status: number;
    payload?: unknown;

    constructor(message: string, status: number, payload?: unknown) {
        super(message);
        this.status = status;
        this.payload = payload;
    }
}

export function getWsUrl(path: string): string {
    const normalized = path.startsWith('/') ? path : `/${path}`;
    const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${proto}//${window.location.host}/mysterycity${normalized}`;
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
    const normalizedPath = path.startsWith('/') ? path : `/${path}`;
    const headers: Record<string, string> = {
        ...(init.headers as Record<string, string> | undefined),
    };

    // Le backend exige application/json (@Consumes) — un POST/PUT/PATCH
    // sans corps renverrait 415. On envoie un objet vide par défaut.
    const method = (init.method ?? 'GET').toUpperCase();
    const hasBody = init.body != null;
    const effectiveInit: RequestInit = { ...init };
    if (!hasBody && ['POST', 'PUT', 'PATCH'].includes(method)) {
        effectiveInit.body = '{}';
    }
    if (effectiveInit.body && !headers['Content-Type']) {
        headers['Content-Type'] = 'application/json';
    }

    let res: Response;
    try {
        res = await fetch(`${API_BASE}${normalizedPath}`, {
            ...effectiveInit,
            credentials: 'include',
            headers,
        });
    } catch {
        throw new ApiError('Serveur WildFly inaccessible (vérifie le port 8080 et le WAR)', 0);
    }

    if (res.status === 204) {
        return undefined as T;
    }

    const text = await res.text();
    let data: unknown = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    if (!res.ok) {
        const obj = typeof data === 'object' && data !== null ? (data as Record<string, unknown>) : null;
        const rawMsg =
            (typeof obj?.erreur === 'string' && obj.erreur) ||
            (typeof obj?.error === 'string' && obj.error) ||
            (typeof obj?.message === 'string' && obj.message) ||
            (typeof data === 'string' && data.trim()) ||
            `Erreur HTTP ${res.status}`;
        throw new ApiError(rawMsg, res.status, data);
    }

    return data as T;
}