import { Link, useLocation, useNavigate } from 'react-router-dom';
import React, { useEffect } from 'react';
import { Bell, Compass, LogOut, Settings, Shield, Trophy } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { apiFetch } from '../api/client';

export function Navbar() {
    const { user, isGuest, isAdmin, logout } = useAuth();
    const location = useLocation();
    const navigate = useNavigate();
    const [unreadCount, setUnreadCount] = React.useState(0);

    const refreshCount = React.useCallback(() => {
        if (isGuest) return;
        apiFetch<{ unread?: number } | number>('/notifications/mine/unread-count')
            .then(res => {
                const n = typeof res === 'number' ? res : (res?.unread ?? 0);
                setUnreadCount(n);
            })
            .catch(() => setUnreadCount(0));
    }, [isGuest]);

    useEffect(() => {
        refreshCount();
        const interval = setInterval(refreshCount, 15000);
        const handleRefresh = () => refreshCount();
        window.addEventListener('notification-refresh', handleRefresh);
        return () => {
            clearInterval(interval);
            window.removeEventListener('notification-refresh', handleRefresh);
        };
    }, [refreshCount, location.pathname]);

    const handleLogout = async () => {
        await logout();
        navigate('/login');
    };

    return (
        <header
            style={{
                position: 'sticky',
                top: 0,
                zIndex: 50,
                background: 'rgba(7, 11, 25, 0.92)',
                backdropFilter: 'blur(12px)',
                borderBottom: '1px solid rgba(245, 197, 66, 0.22)',
                padding: '0.65rem 1.25rem',
            }}
        >
            <div
                style={{
                    maxWidth: 1280,
                    margin: '0 auto',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '1rem',
                    flexWrap: 'wrap',
                }}
            >
                <Link
                    to={user ? '/city' : '/login'}
                    style={{ display: 'inline-flex', alignItems: 'center', gap: 10, textDecoration: 'none' }}
                >
                    <img
                        src="/01_logo_mystery_city.png"
                        alt="Mystery City"
                        style={{ height: 40, width: 'auto', objectFit: 'contain', borderRadius: 8 }}
                    />
                    <span style={{ color: '#f5c542', fontWeight: 800, letterSpacing: '0.06em', fontSize: '1.05rem' }}>
                        MYSTERY CITY
                    </span>
                </Link>

                {user ? (
                    <nav style={{ display: 'flex', alignItems: 'center', gap: '0.65rem', flexWrap: 'wrap' }}>
                        <Link
                            to="/city"
                            className={location.pathname === '/city' ? 'mc-btn' : 'mc-btn-secondary'}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0.45rem 0.8rem', fontSize: '0.88rem' }}
                        >
                            <Compass size={15} /> Ville
                        </Link>
                        <Link
                            to="/leaderboard"
                            className={location.pathname === '/leaderboard' ? 'mc-btn' : 'mc-btn-secondary'}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0.45rem 0.8rem', fontSize: '0.88rem' }}
                        >
                            <Trophy size={15} /> Classement
                        </Link>
                        {!isGuest && (
                            <>
                                {!isAdmin && (
                                <Link
                                    to="/notifications"
                                    className="mc-btn-secondary"
                                    style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0.45rem 0.8rem', fontSize: '0.88rem', position: 'relative' }}
                                >
                                    <Bell size={15} /> Notifs
                                    {unreadCount > 0 && (
                                        <span
                                            style={{
                                                position: 'absolute',
                                                top: '-4px',
                                                right: '-4px',
                                                background: '#ef4444',
                                                color: 'white',
                                                fontSize: '0.65rem',
                                                fontWeight: 'bold',
                                                minWidth: '16px',
                                                height: '16px',
                                                borderRadius: '9999px',
                                                display: 'flex',
                                                alignItems: 'center',
                                                justifyContent: 'center',
                                                padding: '0 4px',
                                                border: '2px solid rgba(7, 11, 25, 0.92)',
                                            }}
                                        >
                                            {unreadCount > 9 ? '+9' : unreadCount}
                                        </span>
                                    )}
                                </Link>
                                )}
                                <Link
                                    to="/settings"
                                    className="mc-btn-secondary"
                                    style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0.45rem 0.8rem', fontSize: '0.88rem' }}
                                >
                                    <Settings size={15} /> Paramètres
                                </Link>
                            </>
                        )}
                        {isAdmin && (
                            <Link
                                to="/admin"
                                className="mc-btn-secondary"
                                style={{
                                    display: 'inline-flex',
                                    alignItems: 'center',
                                    gap: 6,
                                    padding: '0.45rem 0.8rem',
                                    fontSize: '0.88rem',
                                    borderColor: 'rgba(245, 197, 66, 0.55)',
                                    color: '#f5c542',
                                }}
                            >
                                <Shield size={15} /> Admin
                            </Link>
                        )}
                        <div
                            style={{
                                padding: '0.4rem 0.75rem',
                                borderRadius: 999,
                                background: 'rgba(245, 197, 66, 0.14)',
                                border: '1px solid rgba(245, 197, 66, 0.35)',
                                color: '#f8fafc',
                                fontSize: '0.84rem',
                                fontWeight: 600,
                            }}
                        >
                            {isGuest ? 'Mode Visiteur (Lecture)' : `${user.username} · Niv. ${user.level ?? 1} (${user.xp ?? 0} XP)`}
                        </div>
                        <button
                            type="button"
                            onClick={handleLogout}
                            className="mc-btn-secondary"
                            style={{ padding: '0.45rem 0.7rem' }}
                            title="Déconnexion"
                        >
                            <LogOut size={15} />
                        </button>
                    </nav>
                ) : (
                    <div style={{ display: 'flex', gap: '0.6rem', alignItems: 'center' }}>
                        <Link
                            to="/leaderboard"
                            className={location.pathname === '/leaderboard' ? 'mc-btn' : 'mc-btn-secondary'}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                        >
                            <Trophy size={15} /> Classement
                        </Link>
                        <Link to="/login" className="mc-btn-secondary">
                            Connexion
                        </Link>
                        <Link to="/register" className="mc-btn">
                            S&apos;inscrire
                        </Link>
                    </div>
                )}
            </div>
        </header>
    );
}