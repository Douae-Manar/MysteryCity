import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { apiFetch } from '../api/client';

export interface AuthUser {
    id?: number | string;
    username?: string;
    email?: string;
    role?: string;
    level?: number;
    totalXp?: number;
    xp?: number;
    lightMode?: boolean;
    guest?: boolean;
}

interface AuthContextValue {
    user: AuthUser | null;
    isGuest: boolean;
    isAdmin: boolean;
    loading: boolean;
    login: (identifier: string, password: string) => Promise<void>;
    loginAsGuest: () => void;
    logout: () => Promise<void>;
    refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

const GUEST_KEY = 'mc_guest_mode';

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<AuthUser | null>(null);
    const [isGuest, setIsGuest] = useState<boolean>(() => localStorage.getItem(GUEST_KEY) === '1');
    const [loading, setLoading] = useState(true);

    const refreshUser = async () => {
        try {
            const data = await apiFetch<AuthUser>('/auth/me');
            if (data && (data.id || data.username || data.email)) {
                localStorage.removeItem(GUEST_KEY);
                setIsGuest(false);
                let lightMode: boolean | undefined;
                try {
                    const settings = await apiFetch<{ lightMode?: boolean }>('/settings');
                    lightMode = settings?.lightMode;
                } catch {
                    // paramètres indisponibles
                }
                setUser({
                    ...data,
                    xp: data.xp ?? data.totalXp ?? 0,
                    lightMode,
                });
                return;
            }
        } catch {
            // session absente
        }
        localStorage.removeItem(GUEST_KEY);
        setIsGuest(false);
        setUser(null);
    };

    useEffect(() => {
        refreshUser().finally(() => setLoading(false));
    }, []);

    const login = async (identifier: string, password: string) => {
        await apiFetch('/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                identifier,
                username: identifier,
                email: identifier,
                password,
            }),
        });
        localStorage.removeItem(GUEST_KEY);
        setIsGuest(false);
        await refreshUser();
    };

    const loginAsGuest = () => {
        localStorage.setItem(GUEST_KEY, '1');
        setIsGuest(true);
        setUser({
            id: 'guest',
            username: 'Visiteur',
            role: 'VISITOR',
            level: 1,
            xp: 0,
            guest: true,
        });
    };

    const logout = async () => {
        try {
            await apiFetch('/auth/logout', { method: 'POST' });
        } catch {
            // ignore
        }
        localStorage.removeItem(GUEST_KEY);
        setIsGuest(false);
        setUser(null);
    };

    const isAdmin = Boolean(
        !isGuest &&
        user &&
        (String(user.role || '').toUpperCase() === 'ADMIN' ||
            String(user.username || '').toLowerCase() === 'admin')
    );

    return (
        <AuthContext.Provider
            value={{
                user,
                isGuest,
                isAdmin,
                loading,
                login,
                loginAsGuest,
                logout,
                refreshUser,
            }}
        >
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    const ctx = useContext(AuthContext);
    if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
    return ctx;
}