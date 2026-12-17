import { useEffect, useState, type SyntheticEvent } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, BellRing, ShieldAlert, Users, Activity } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface AdminUser {
    id?: string | number;
    pseudo?: string;
    username?: string;
    email?: string;
    role?: string;
    level?: number;
    niveau?: number;
    totalXp?: number;
    xp?: number;
}

interface AdminStats {
    totalUsers?: number;
    totalGames?: number;
    activeRooms?: number;
}

export function AdminPage() {
    const { user } = useAuth();
    const [stats, setStats] = useState<AdminStats>({});
    const [users, setUsers] = useState<AdminUser[]>([]);
    const [loading, setLoading] = useState(true);
    const [broadcastTitle, setBroadcastTitle] = useState('');
    const [broadcastMsg, setBroadcastMsg] = useState('');
    const [sending, setSending] = useState(false);

    const isAdmin = String(user?.role || '').toUpperCase().includes('ADMIN');

    useEffect(() => {
        if (!isAdmin) {
            setLoading(false);
            return;
        }

        Promise.all([
            apiFetch<AdminStats>('/admin/stats').catch(() => ({})),
            apiFetch<any>('/admin/users').catch(() => []),
        ])
            .then(([statsData, usersData]) => {
                setStats(statsData ?? {});
                const list = Array.isArray(usersData)
                    ? usersData
                    : Array.isArray(usersData?.users)
                        ? usersData.users
                        : [];
                setUsers(list);
            })
            .finally(() => setLoading(false));
    }, [isAdmin]);

    const handleBroadcast = async (e: SyntheticEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (!broadcastMsg.trim()) {
            toast.error('Veuillez saisir un message.');
            return;
        }

        setSending(true);
        try {
            await apiFetch('/admin/notifications/broadcast', {
                method: 'POST',
                body: JSON.stringify({
                    title: broadcastTitle.trim() || 'Annonce Mystery City',
                    message: broadcastMsg.trim(),
                }),
            });
            toast.success('Notification envoyée à tous les joueurs !');
            setBroadcastTitle('');
            setBroadcastMsg('');
        } catch (err) {
            toast.error(
                err instanceof ApiError
                    ? err.message
                    : 'Impossible d’envoyer l’annonce pour le moment.'
            );
        } finally {
            setSending(false);
        }
    };

    if (!isAdmin) {
        return (
            <div style={{ maxWidth: 680, margin: '3rem auto', padding: '0 1.25rem' }}>
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                    <ShieldAlert size={40} color="#fca5a5" style={{ margin: '0 auto 0.75rem' }} />
                    <h2 style={{ margin: '0 0 0.5rem' }}>Accès restreint</h2>
                    <p style={{ color: '#94a3b8', marginBottom: '1.5rem' }}>
                        Cet espace est réservé aux administrateurs de Mystery City.
                    </p>
                    <Link to="/city" className="mc-btn">
                        Retourner à la ville
                    </Link>
                </div>
            </div>
        );
    }

    return (
        <div style={{ maxWidth: 1020, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div style={{ marginBottom: '1.25rem' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>
            </div>

            <div className="mc-card" style={{ padding: '1.75rem', marginBottom: '1.5rem' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                    <ShieldAlert size={16} /> ADMINISTRATION
                </div>
                <h1 style={{ margin: '0.3rem 0 0.25rem', fontSize: '1.8rem' }}>Tableau de bord Admin</h1>
                <p style={{ margin: 0, color: '#94a3b8' }}>
                    Supervisez les joueurs, les rooms actives et envoyez des annonces globales.
                </p>
            </div>

            <div
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
                    gap: '1rem',
                    marginBottom: '1.5rem',
                }}
            >
                <div className="mc-card" style={{ padding: '1.25rem' }}>
                    <div style={{ color: '#94a3b8', fontSize: '0.85rem', display: 'flex', alignItems: 'center', gap: 6 }}>
                        <Users size={15} color="#f5c542" /> Joueurs inscrits
                    </div>
                    <strong style={{ fontSize: '1.6rem', display: 'block', marginTop: 6 }}>
                        {stats.totalUsers ?? users.length}
                    </strong>
                </div>

                <div className="mc-card" style={{ padding: '1.25rem' }}>
                    <div style={{ color: '#94a3b8', fontSize: '0.85rem', display: 'flex', alignItems: 'center', gap: 6 }}>
                        <Activity size={15} color="#22c55e" /> Parties jouées
                    </div>
                    <strong style={{ fontSize: '1.6rem', display: 'block', marginTop: 6 }}>
                        {stats.totalGames ?? 0}
                    </strong>
                </div>

                <div className="mc-card" style={{ padding: '1.25rem' }}>
                    <div style={{ color: '#94a3b8', fontSize: '0.85rem', display: 'flex', alignItems: 'center', gap: 6 }}>
                        <BellRing size={15} color="#38bdf8" /> Rooms actives
                    </div>
                    <strong style={{ fontSize: '1.6rem', display: 'block', marginTop: 6 }}>
                        {stats.activeRooms ?? 0}
                    </strong>
                </div>
            </div>

            <div
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))',
                    gap: '1.35rem',
                }}
            >
                <div className="mc-card" style={{ padding: '1.5rem' }}>
                    <h3 style={{ marginTop: 0 }}>Envoyer une annonce globale</h3>
                    <form onSubmit={handleBroadcast} style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
                        <input
                            className="mc-input"
                            type="text"
                            value={broadcastTitle}
                            onChange={(e) => setBroadcastTitle(e.target.value)}
                            placeholder="Titre (ex. Maintenance ou Événement)"
                        />
                        <textarea
                            className="mc-input"
                            rows={4}
                            value={broadcastMsg}
                            onChange={(e) => setBroadcastMsg(e.target.value)}
                            placeholder="Message à envoyer à tous les joueurs..."
                            style={{ resize: 'vertical' }}
                        />
                        <button type="submit" className="mc-btn" disabled={sending}>
                            {sending ? 'Envoi en cours...' : 'Diffuser la notification'}
                        </button>
                    </form>
                </div>

                <div className="mc-card" style={{ padding: '1.5rem' }}>
                    <h3 style={{ marginTop: 0 }}>Joueurs récents</h3>
                    {loading ? (
                        <p style={{ color: '#94a3b8', margin: 0 }}>Chargement...</p>
                    ) : users.length === 0 ? (
                        <p style={{ color: '#94a3b8', margin: 0 }}>Aucun joueur retourné par l&apos;API.</p>
                    ) : (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.55rem', maxHeight: 280, overflowY: 'auto' }}>
                            {users.map((u, idx) => (
                                <div
                                    key={u.id ?? idx}
                                    style={{
                                        padding: '0.65rem 0.85rem',
                                        borderRadius: 10,
                                        background: 'rgba(9, 13, 28, 0.65)',
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        alignItems: 'center',
                                        fontSize: '0.88rem',
                                    }}
                                >
                                    <div>
                                        <strong>{u.pseudo || u.username || `Utilisateur #${idx + 1}`}</strong>
                                        <div style={{ color: '#94a3b8', fontSize: '0.78rem' }}>
                                            {u.email || u.role || 'PLAYER'}
                                        </div>
                                    </div>
                                    <div style={{ color: '#f5c542', fontWeight: 700 }}>
                                        Niv. {u.level ?? u.niveau ?? 1} · {u.totalXp ?? u.xp ?? 0} XP
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}