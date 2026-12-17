import React, { createContext, useContext, useEffect, useState } from 'react';
import { toast } from 'sonner';
import { apiFetch } from '../api/client';
import { ReconnectingWebSocket } from '../api/wsClient';

export interface UserProfile {
    id: number;
    username?: string;
    pseudo?: string;
    email?: string;
    role?: string;
    totalXp?: number;
    xp?: number;
    level?: number;
    niveau?: number;
    lightMode?: boolean;
}

interface AuthContextValue {
    user: UserProfile | null;
    loading: boolean;
    refreshUser: () => Promise<UserProfile | null>;
    login: (username: string, password: string) => Promise<void>;
    register: (username: string, email: string, password: string) => Promise<void>;
    logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
    const [user, setUser] = useState<UserProfile | null>(null);
    const [loading, setLoading] = useState(true);

    const refreshUser = async (): Promise<UserProfile | null> => {
        try {
            const me = await apiFetch<UserProfile>('/me');
            setUser(me);
            return me;
        } catch {
            setUser(null);
            return null;
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        refreshUser();
    }, []);

    useEffect(() => {
        if (!user?.id) return;
        const ws = new ReconnectingWebSocket(
            `/ws/notifications/${user.id}`,
            (msg) => {
                if (msg?.type === 'notification' || msg?.message) {
                    toast.info(msg.message || msg.title || 'Nouvelle notification !');
                }
                refreshUser();
            }
        );
        return () => ws.close();
    }, [user?.id]);

    const login = async (username: string, password: string) => {
        await apiFetch('/auth/login', {
            method: 'POST',
            body: JSON.stringify({ username, password }),
        });
        await refreshUser();
    };

    const register = async (username: string, email: string, password: string) => {
        await apiFetch('/auth/register', {
            method: 'POST',
            body: JSON.stringify({ username, email, password }),
        });
        await refreshUser();
    };

    const logout = async () => {
        try {
            await apiFetch('/auth/logout', { method: 'POST' });
        } finally {
            setUser(null);
        }
    };

    return (
        <AuthContext.Provider value={{ user, loading, refreshUser, login, register, logout }}>
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    const ctx = useContext(AuthContext);
    if (!ctx) {
        throw new Error('useAuth doit être utilisé dans AuthProvider');
    }
    return ctx;
}