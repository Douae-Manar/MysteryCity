import { Link, useNavigate } from 'react-router-dom';
import { Bell, Compass, LogOut, Settings, Shield, Trophy, User } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function Navbar() {
    const { user, logout } = useAuth();
    const navigate = useNavigate();

    const pseudo = user?.pseudo || user?.username || 'Joueur';
    const level = user?.level ?? user?.niveau ?? 1;
    const xp = user?.totalXp ?? user?.xp ?? 0;
    const isAdmin = user?.role?.toUpperCase() === 'ADMIN';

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
                background: 'rgba(7, 11, 25, 0.88)',
                borderBottom: '1px solid rgba(245, 197, 66, 0.22)',
                backdropFilter: 'blur(12px)',
            }}
        >
            <div
                style={{
                    maxWidth: 1200,
                    margin: '0 auto',
                    padding: '0.65rem 1.25rem',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '1rem',
                    flexWrap: 'wrap',
                }}
            >
                <Link
                    to={user ? '/city' : '/'}
                    style={{ display: 'flex', alignItems: 'center', gap: '0.6rem', fontWeight: 800, color: '#f5c542' }}
                >
                    <img
                        src="/images/01_logo_mystery_city.png"
                        alt="Mystery City"
                        style={{ width: 38, height: 38, borderRadius: 10, objectFit: 'cover' }}
                    />
                    <span style={{ fontSize: '1.1rem', letterSpacing: 0.5 }}>MYSTERY CITY</span>
                </Link>

                {user ? (
                    <nav style={{ display: 'flex', alignItems: 'center', gap: '0.9rem', flexWrap: 'wrap' }}>
                        <Link to="/city" style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.92rem' }}>
                            <Compass size={16} /> Ville
                        </Link>
                        <Link to="/leaderboard" style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.92rem' }}>
                            <Trophy size={16} /> Classement
                        </Link>
                        <Link to="/notifications" style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.92rem' }}>
                            <Bell size={16} /> Notifs
                        </Link>
                        <Link to="/settings" style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.92rem' }}>
                            <Settings size={16} /> Paramètres
                        </Link>
                        {isAdmin && (
                            <Link
                                to="/admin"
                                style={{ display: 'flex', alignItems: 'center', gap: 5, fontSize: '0.92rem', color: '#f5c542' }}
                            >
                                <Shield size={16} /> Admin
                            </Link>
                        )}

                        <Link
                            to="/dashboard"
                            className="mc-card"
                            style={{
                                padding: '0.3rem 0.7rem',
                                borderRadius: 999,
                                display: 'flex',
                                alignItems: 'center',
                                gap: 6,
                                fontSize: '0.85rem',
                            }}
                        >
                            <User size={14} color="#f5c542" />
                            <span>{pseudo}</span>
                            <span style={{ color: '#f5c542', fontWeight: 700 }}>Niv. {level}</span>
                            <span style={{ color: '#94a3b8' }}>({xp} XP)</span>
                        </Link>

                        <button
                            onClick={handleLogout}
                            className="mc-btn-secondary"
                            style={{ padding: '0.4rem 0.75rem', display: 'flex', alignItems: 'center', gap: 5 }}
                        >
                            <LogOut size={15} />
                        </button>
                    </nav>
                ) : (
                    <div style={{ display: 'flex', gap: '0.6rem' }}>
                        <Link to="/login" className="mc-btn-secondary">
                            Connexion
                        </Link>
                        <Link to="/register" className="mc-btn">
                            S'inscrire
                        </Link>
                    </div>
                )}
            </div>
        </header>
    );
}