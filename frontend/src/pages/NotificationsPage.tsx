import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Bell, CheckCheck, RefreshCw } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';

interface NotificationItem {
    id?: number | string;
    title?: string;
    message?: string;
    read?: boolean;
    isRead?: boolean;
    createdAt?: string;
}

export function NotificationsPage() {
    const [items, setItems] = useState<NotificationItem[]>([]);
    const [loading, setLoading] = useState(false);

    const loadNotifications = async () => {
        setLoading(true);
        try {
            const data = await apiFetch<NotificationItem[] | { notifications?: NotificationItem[] }>('/notifications/mine');
            const list = Array.isArray(data)
                ? data
                : Array.isArray(data?.notifications)
                    ? data.notifications
                    : [];
            setItems(list);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement des notifications impossible');
        } finally {
            setLoading(false);
        }
    };

    const markAllRead = async () => {
        try {
            await apiFetch('/notifications/read-all', { method: 'PUT' });
            setItems((prev) => prev.map((n) => ({ ...n, read: true, isRead: true })));
            toast.success('Toutes les notifications sont marquées comme lues');
        } catch {
            toast.error('Action impossible');
        }
    };

    useEffect(() => {
        loadNotifications();
    }, []);

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.84), rgba(6, 10, 24, 0.94)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 880, margin: '0 auto' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1.25rem', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'flex', gap: 8 }}>
                        <button
                            type="button"
                            onClick={markAllRead}
                            className="mc-btn-secondary"
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                        >
                            <CheckCheck size={15} /> Tout lire
                        </button>
                        <button
                            type="button"
                            onClick={loadNotifications}
                            disabled={loading}
                            className="mc-btn-secondary"
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                        >
                            <RefreshCw size={15} /> {loading ? '...' : 'Actualiser'}
                        </button>
                    </div>
                </div>

                <div className="mc-card" style={{ padding: '1.75rem', background: 'rgba(9, 14, 30, 0.92)' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: '1.25rem' }}>
                        <Bell size={24} color="#f5c542" />
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>Notifications</h1>
                    </div>

                    {items.length === 0 ? (
                        <p style={{ color: '#94a3b8', margin: 0 }}>
                            {loading ? 'Chargement...' : 'Aucune notification pour le moment.'}
                        </p>
                    ) : (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
                            {items.map((n, idx) => (
                                <div
                                    key={n.id ?? idx}
                                    style={{
                                        padding: '0.9rem 1rem',
                                        borderRadius: 12,
                                        background: (n.read ?? n.isRead) ? 'rgba(15, 23, 42, 0.65)' : 'rgba(245, 197, 66, 0.1)',
                                        border: (n.read ?? n.isRead)
                                            ? '1px solid rgba(148, 163, 184, 0.18)'
                                            : '1px solid rgba(245, 197, 66, 0.45)',
                                    }}
                                >
                                    <div style={{ fontWeight: 700, color: '#f8fafc', marginBottom: 4 }}>
                                        {n.title || 'Mystery City'}
                                    </div>
                                    <div style={{ color: '#cbd5e1', fontSize: '0.92rem' }}>{n.message}</div>
                                    {n.createdAt && (
                                        <div style={{ color: '#64748b', fontSize: '0.78rem', marginTop: 6 }}>
                                            {n.createdAt}
                                        </div>
                                    )}
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}