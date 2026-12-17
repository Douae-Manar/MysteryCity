import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Crown, Medal, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface LeaderboardEntry {
    id?: string | number;
    rank?: number;
    pseudo?: string;
    username?: string;
    level?: number;
    niveau?: number;
    totalXp?: number;
    xp?: number;
    score?: number;
}

export function LeaderboardPage() {
    const { user } = useAuth();
    const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
    const [loading, setLoading] = useState(true);
    const [errorMsg, setErrorMsg] = useState<string | null>(null);

    useEffect(() => {
        apiFetch<any>('/leaderboard')
            .then((res) => {
                const list = Array.isArray(res)
                    ? res
                    : Array.isArray(res?.entries)
                        ? res.entries
                        : Array.isArray(res?.leaderboard)
                            ? res.leaderboard
                            : [];
                setEntries(list);
            })
            .catch((err) => {
                setErrorMsg(
                    err instanceof ApiError
                        ? err.message
                        : 'Impossible de charger le classement pour le moment.'
                );
            })
            .finally(() => setLoading(false));
    }, []);

    const currentPseudo = (user?.pseudo || user?.username || '').toLowerCase();

    return (
        <div style={{ maxWidth: 960, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div style={{ marginBottom: '1.25rem' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>
            </div>

            <div className="mc-card" style={{ padding: '1.75rem', marginBottom: '1.5rem' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                    <Trophy size={16} /> CLASSEMENT GÉNÉRAL
                </div>
                <h1 style={{ margin: '0.3rem 0 0.25rem', fontSize: '1.8rem' }}>Panthéon de Mystery City</h1>
                <p style={{ margin: 0, color: '#94a3b8' }}>
                    Comparez votre progression, votre niveau et votre XP avec les autres joueurs.
                </p>
            </div>

            <div className="mc-card" style={{ padding: '1.5rem' }}>
                {loading ? (
                    <p style={{ color: '#94a3b8', margin: 0 }}>Chargement du classement...</p>
                ) : errorMsg ? (
                    <p style={{ color: '#fca5a5', margin: 0 }}>{errorMsg}</p>
                ) : entries.length === 0 ? (
                    <p style={{ color: '#94a3b8', margin: 0 }}>
                        Aucun joueur classé pour le moment. Participez à des défis pour apparaître ici !
                    </p>
                ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem' }}>
                        {entries.map((item, idx) => {
                            const rank = item.rank ?? idx + 1;
                            const name = item.pseudo || item.username || `Joueur #${idx + 1}`;
                            const level = item.level ?? item.niveau ?? 1;
                            const xp = item.totalXp ?? item.xp ?? item.score ?? 0;
                            const isMe = currentPseudo !== '' && name.toLowerCase() === currentPseudo;

                            return (
                                <div
                                    key={item.id ?? `${name}-${idx}`}
                                    style={{
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        alignItems: 'center',
                                        padding: '0.85rem 1.1rem',
                                        borderRadius: 12,
                                        background: isMe
                                            ? 'rgba(245, 197, 66, 0.14)'
                                            : 'rgba(9, 13, 28, 0.65)',
                                        border: isMe
                                            ? '1px solid rgba(245, 197, 66, 0.5)'
                                            : '1px solid rgba(148, 163, 184, 0.16)',
                                    }}
                                >
                                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
                    <span
                        style={{
                            width: 30,
                            textAlign: 'center',
                            fontWeight: 800,
                            color: rank === 1 ? '#f5c542' : rank === 2 ? '#e2e8f0' : rank === 3 ? '#d97706' : '#94a3b8',
                        }}
                    >
                      {rank === 1 ? <Crown size={18} color="#f5c542" /> : rank <= 3 ? <Medal size={17} /> : `#${rank}`}
                    </span>
                                        <div>
                                            <strong>{name}</strong>
                                            {isMe && (
                                                <span
                                                    style={{
                                                        marginLeft: 8,
                                                        fontSize: '0.75rem',
                                                        color: '#f5c542',
                                                        fontWeight: 700,
                                                    }}
                                                >
                          (Vous)
                        </span>
                                            )}
                                            <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Niveau {level}</div>
                                        </div>
                                    </div>

                                    <div style={{ fontWeight: 700, color: '#f5c542' }}>{xp} XP</div>
                                </div>
                            );
                        })}
                    </div>
                )}
            </div>
        </div>
    );
}