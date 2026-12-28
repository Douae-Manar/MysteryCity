import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Bell, CheckCheck, RefreshCw, ChevronDown, ChevronUp, Sparkles, Check, Trash2 } from 'lucide-react';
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
    const [expanded, setExpanded] = useState<Set<number | string>>(new Set());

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
            await apiFetch('/notifications/mine', { method: 'PATCH', body: '{"isRead":true}' });
            setItems((prev) => prev.map((n) => ({ ...n, read: true, isRead: true })));
            window.dispatchEvent(new Event('notification-refresh'));
            toast.success('Toutes les notifications sont marquées comme lues');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Action impossible');
        }
    };

    const markAsRead = async (id: number | string) => {
        try {
            await apiFetch(`/notifications/${id}`, { method: 'PATCH', body: '{"isRead":true}' });
            setItems((prev) => prev.map((n, i) => ((n.id ?? i) === id ? { ...n, read: true, isRead: true } : n)));
            window.dispatchEvent(new Event('notification-refresh'));
            toast.success('Notification marquée comme lue');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de marquer comme lu');
        }
    };

    const deleteNotification = async (id: number | string) => {
        try {
            await apiFetch(`/notifications/${id}`, { method: 'DELETE' });
            setItems((prev) => prev.filter((n) => (n.id ?? -1) !== id));
            window.dispatchEvent(new Event('notification-refresh'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    const deleteReadNotifications = async () => {
        try {
            await apiFetch('/notifications/mine?lues=true', { method: 'DELETE' });
            setItems((prev) => prev.filter((n) => !(n.read ?? n.isRead)));
            window.dispatchEvent(new Event('notification-refresh'));
            toast.success('Notifications lues supprimées');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    const toggleExpand = (id: number | string) => {
        setExpanded((prev) => {
            const next = new Set(prev);
            if (next.has(id)) next.delete(id);
            else next.add(id);
            return next;
        });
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
                        {items.some((n) => n.read ?? n.isRead) && (
                            <button
                                type="button"
                                onClick={deleteReadNotifications}
                                className="mc-btn-secondary"
                                style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                                title="Supprime toutes les notifications déjà lues"
                            >
                                <Trash2 size={15} /> Effacer les lues
                            </button>
                        )}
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
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                            {items.map((n, idx) => {
                                const notifId = n.id ?? idx;
                                const isRead = n.read ?? n.isRead;
                                const isExpanded = !isRead || expanded.has(notifId);
                                return (
                                    <div
                                        key={notifId}
                                        onClick={() => (isRead ? toggleExpand(notifId) : markAsRead(notifId))}
                                        style={{
                                            padding: isExpanded ? '0.9rem 1rem' : '0.6rem 0.9rem',
                                            borderRadius: 10,
                                            cursor: 'pointer',
                                            background: isRead ? 'rgba(30, 41, 59, 0.6)' : 'linear-gradient(135deg, rgba(245, 197, 66, 0.18), rgba(245, 197, 66, 0.08))',
                                            border: isRead
                                                ? '1px solid rgba(71, 85, 105, 0.4)'
                                                : '2px solid #f5c542',
                                            boxShadow: isRead ? 'none' : '0 0 12px rgba(245, 197, 66, 0.4)',
                                            transition: 'all 0.2s ease',
                                        }}
                                    >
                                        <div style={{ display: 'flex', alignItems: 'flex-start', gap: 8 }}>
                                            {!isRead && <Sparkles size={14} color="#f5c542" style={{ flexShrink: 0, marginTop: 2 }} />}
                                            <div style={{ flex: 1, minWidth: 0 }}>
                                                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
                                                    <div style={{ fontWeight: isRead ? 500 : 700, color: isRead ? '#94a3b8' : '#f8fafc', fontSize: isRead ? '0.88rem' : '0.95rem' }}>
                                                        {n.title || 'Mystery City'}
                                                    </div>
                                                    <div style={{ display: 'flex', gap: 4 }}>
                                                        {!isRead && (
                                                            <button
                                                                type="button"
                                                                onClick={(e) => { e.stopPropagation(); markAsRead(notifId); }}
                                                                title="Marquer comme lu"
                                                                style={{
                                                                    background: 'none',
                                                                    border: 'none',
                                                                    color: '#4ade80',
                                                                    cursor: 'pointer',
                                                                    padding: 2,
                                                                    display: 'flex',
                                                                }}
                                                            >
                                                                <Check size={14} />
                                                            </button>
                                                        )}
                                                        {isRead && (
                                                            <button
                                                                type="button"
                                                                onClick={(e) => { e.stopPropagation(); toggleExpand(notifId); }}
                                                                style={{
                                                                    background: 'none',
                                                                    border: 'none',
                                                                    color: '#64748b',
                                                                    cursor: 'pointer',
                                                                    padding: 2,
                                                                    display: 'flex',
                                                                }}
                                                            >
                                                                {isExpanded ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                                                            </button>
                                                        )}
                                                        {n.id != null && (
                                                            <button
                                                                type="button"
                                                                onClick={(e) => { e.stopPropagation(); deleteNotification(notifId); }}
                                                                title="Supprimer cette notification"
                                                                style={{
                                                                    background: 'none',
                                                                    border: 'none',
                                                                    color: '#64748b',
                                                                    cursor: 'pointer',
                                                                    padding: 2,
                                                                    display: 'flex',
                                                                }}
                                                            >
                                                                <Trash2 size={14} />
                                                            </button>
                                                        )}
                                                    </div>
                                                </div>
                                                {isExpanded && (
                                                    <>
                                                        <div style={{ color: isRead ? '#64748b' : '#cbd5e1', fontSize: isRead ? '0.82rem' : '0.9rem', marginTop: 4, lineHeight: 1.4 }}>
                                                            {n.message}
                                                        </div>
                                                        {n.createdAt && (
                                                            <div style={{ color: '#475569', fontSize: isRead ? '0.7rem' : '0.75rem', marginTop: 6 }}>
                                                                {n.createdAt}
                                                            </div>
                                                        )}
                                                    </>
                                                )}
                                            </div>
                                        </div>
                                    </div>
                                );
                            })}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}