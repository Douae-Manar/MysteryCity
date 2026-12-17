import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Bell, Check, CheckCheck } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import * as wsModule from '../api/wsClient';

interface NotificationItem {
    id: number | string;
    title?: string;
    message?: string;
    body?: string;
    read?: boolean;
    isRead?: boolean;
    createdAt?: string;
}

function resolveWsClient(): any {
    const mod = wsModule as any;
    if (typeof mod.getWsClient === 'function') return mod.getWsClient();
    if (mod.wsClient) return mod.wsClient;
    if (mod.default) {
        return typeof mod.default === 'function' ? mod.default() : mod.default;
    }
    return null;
}

export function NotificationsPage() {
    const [items, setItems] = useState<NotificationItem[]>([]);
    const [loading, setLoading] = useState(true);
    const [errorMsg, setErrorMsg] = useState<string | null>(null);

    const loadNotifications = () => {
        setLoading(true);
        setErrorMsg(null);
        apiFetch<any>('/notifications')
            .then((res) => {
                const list = Array.isArray(res)
                    ? res
                    : Array.isArray(res?.notifications)
                        ? res.notifications
                        : [];
                setItems(list);
            })
            .catch((err) => {
                setErrorMsg(
                    err instanceof ApiError
                        ? err.message
                        : 'Impossible de charger les notifications.'
                );
            })
            .finally(() => setLoading(false));
    };

    useEffect(() => {
        loadNotifications();

        const ws = resolveWsClient();
        if (!ws || typeof ws.on !== 'function') return;

        const handleNewNotif = (payload: any) => {
            if (!payload) return;
            const incoming: NotificationItem = {
                id: payload.id ?? `ws-${Date.now()}`,
                title: payload.title || 'Nouvelle notification',
                message: payload.message || payload.body || '',
                read: false,
                createdAt: new Date().toLocaleTimeString(),
            };
            setItems((prev) => [incoming, ...prev]);
        };

        ws.on('notification', handleNewNotif);
        ws.on('notifications', handleNewNotif);

        return () => {
            if (typeof ws.off === 'function') {
                ws.off('notification', handleNewNotif);
                ws.off('notifications', handleNewNotif);
            }
        };
    }, []);

    const markAsRead = async (id: number | string) => {
        setItems((prev) =>
            prev.map((n) => (n.id === id ? { ...n, read: true, isRead: true } : n))
        );
        try {
            await apiFetch(`/notifications/${id}/read`, { method: 'POST' });
        } catch {
            // Garde l'état local mis à jour si l'endpoint diffère
        }
    };

    const markAllAsRead = async () => {
        const unread = items.filter((n) => !(n.read || n.isRead));
        setItems((prev) => prev.map((n) => ({ ...n, read: true, isRead: true })));
        try {
            await Promise.all(
                unread.map((n) =>
                    apiFetch(`/notifications/${n.id}/read`, { method: 'POST' }).catch(() => null)
                )
            );
            toast.success('Toutes les notifications ont été marquées comme lues.');
        } catch {
            // Ignore
        }
    };

    const unreadCount = items.filter((n) => !(n.read || n.isRead)).length;

    return (
        <div style={{ maxWidth: 920, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div style={{ marginBottom: '1.25rem' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>
            </div>

            <div
                className="mc-card"
                style={{
                    padding: '1.65rem',
                    marginBottom: '1.5rem',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    flexWrap: 'wrap',
                    gap: '1rem',
                }}
            >
                <div>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                        <Bell size={16} /> CENTRE DE NOTIFICATIONS
                    </div>
                    <h1 style={{ margin: '0.3rem 0 0.2rem', fontSize: '1.75rem' }}>Vos Notifications</h1>
                    <p style={{ margin: 0, color: '#94a3b8' }}>
                        {unreadCount} non lue{unreadCount > 1 ? 's' : ''} sur {items.length}
                    </p>
                </div>

                {unreadCount > 0 && (
                    <button
                        type="button"
                        className="mc-btn-secondary"
                        onClick={markAllAsRead}
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                    >
                        <CheckCheck size={16} /> Tout marquer comme lu
                    </button>
                )}
            </div>

            <div className="mc-card" style={{ padding: '1.5rem' }}>
                {loading ? (
                    <p style={{ color: '#94a3b8', margin: 0 }}>Chargement des notifications...</p>
                ) : errorMsg ? (
                    <p style={{ color: '#fca5a5', margin: 0 }}>{errorMsg}</p>
                ) : items.length === 0 ? (
                    <p style={{ color: '#94a3b8', margin: 0 }}>Aucune notification pour le moment.</p>
                ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
                        {items.map((n) => {
                            const isRead = Boolean(n.read || n.isRead);
                            return (
                                <div
                                    key={n.id}
                                    style={{
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        alignItems: 'center',
                                        gap: '1rem',
                                        padding: '0.9rem 1.1rem',
                                        borderRadius: 12,
                                        background: isRead ? 'rgba(9, 13, 28, 0.5)' : 'rgba(245, 197, 66, 0.1)',
                                        border: isRead
                                            ? '1px solid rgba(148, 163, 184, 0.15)'
                                            : '1px solid rgba(245, 197, 66, 0.42)',
                                    }}
                                >
                                    <div>
                                        <div style={{ fontWeight: isRead ? 600 : 700, color: '#f8fafc' }}>
                                            {n.title || 'Notification'}
                                        </div>
                                        <div style={{ color: '#cbd5e1', fontSize: '0.9rem', marginTop: 2 }}>
                                            {n.message || n.body || ''}
                                        </div>
                                        {n.createdAt && (
                                            <div style={{ color: '#94a3b8', fontSize: '0.78rem', marginTop: 4 }}>
                                                {n.createdAt}
                                            </div>
                                        )}
                                    </div>

                                    {!isRead && (
                                        <button
                                            type="button"
                                            className="mc-btn-secondary"
                                            onClick={() => markAsRead(n.id)}
                                            style={{
                                                display: 'inline-flex',
                                                alignItems: 'center',
                                                gap: 5,
                                                padding: '0.45rem 0.75rem',
                                                fontSize: '0.82rem',
                                                flexShrink: 0,
                                            }}
                                        >
                                            <Check size={14} /> Marquer lu
                                        </button>
                                    )}
                                </div>
                            );
                        })}
                    </div>
                )}
            </div>
        </div>
    );
}