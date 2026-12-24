import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Trophy, Medal, RefreshCw } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface LeaderboardEntry {
    rank?: number;
    userId?: number | string;
    id?: number | string;
    username?: string;
    level?: number;
    totalXp?: number;
    xp?: number;
    score?: number;
    completedStages?: number;
}

export function LeaderboardPage() {
    const { user, isGuest } = useAuth();
    const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
    const [myRank, setMyRank] = useState<number | null>(null);
    const [loading, setLoading] = useState(false);

    const loadLeaderboard = async () => {
        setLoading(true);
        try {
            const data = await apiFetch<
                LeaderboardEntry[] | { leaderboard?: LeaderboardEntry[]; players?: LeaderboardEntry[] }
            >('/leaderboard?limit=10');

            const list = Array.isArray(data)
                ? data
                : Array.isArray(data?.leaderboard)
                    ? data.leaderboard
                    : Array.isArray(data?.players)
                        ? data.players
                        : [];

            setEntries(list);
        } catch (err) {
            if (err instanceof ApiError) {
                toast.error(`Chargement du classement impossible (${err.status}) : ${err.message}`);
            } else {
                toast.error('Chargement du classement impossible');
            }
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadLeaderboard();
    }, []);

    useEffect(() => {
        if (!user || isGuest) {
            setMyRank(null);
            return;
        }
        let cancelled = false;
        apiFetch<{ rank?: number }>('/leaderboard/rank')
            .then((res) => {
                if (!cancelled && typeof res?.rank === 'number' && res.rank > 0) {
                    setMyRank(res.rank);
                }
            })
            .catch(() => {});
        return () => {
            cancelled = true;
        };
    }, [user, isGuest]);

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
            <div style={{ maxWidth: 920, margin: '0 auto' }}>
                <div
                    style={{
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        marginBottom: '1.25rem',
                        flexWrap: 'wrap',
                        gap: 10,
                    }}
                >
                    <Link
                        to="/city"
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}
                    >
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <button
                        type="button"
                        onClick={loadLeaderboard}
                        disabled={loading}
                        className="mc-btn-secondary"
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                    >
                        <RefreshCw size={15} /> {loading ? 'Actualisation...' : 'Actualiser'}
                    </button>
                </div>

                <div className="mc-card" style={{ padding: '1.75rem', background: 'rgba(9, 14, 30, 0.92)' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: '1.25rem' }}>
                        <Trophy size={26} color="#f5c542" />
                        <h1 style={{ margin: 0, fontSize: '1.65rem' }}>Classement Mystery City</h1>
                        {myRank !== null && (
                            <span style={{ marginLeft: 'auto', color: '#f5c542', fontWeight: 700 }}>
                                Votre rang : #{myRank}
                            </span>
                        )}
                    </div>

                    {entries.length === 0 ? (
                        <p style={{ color: '#94a3b8', margin: 0 }}>
                            {loading ? 'Chargement des scores...' : 'Aucun joueur classé pour le moment.'}
                        </p>
                    ) : (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem' }}>
                            {entries.map((item, idx) => {
                                const rank = item.rank ?? idx + 1;
                                const isTop3 = rank <= 3;
                                const xpValue = item.totalXp ?? item.xp ?? item.score ?? 0;

                                return (
                                    <div
                                        key={item.userId ?? item.id ?? `${item.username}-${idx}`}
                                        style={{
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'space-between',
                                            padding: '0.85rem 1rem',
                                            borderRadius: 12,
                                            background: isTop3 ? 'rgba(245, 197, 66, 0.12)' : 'rgba(15, 23, 42, 0.85)',
                                            border: isTop3
                                                ? '1px solid rgba(245, 197, 66, 0.45)'
                                                : '1px solid rgba(148, 163, 184, 0.2)',
                                        }}
                                    >
                                        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                                            <span
                                                style={{
                                                    width: 30,
                                                    textAlign: 'center',
                                                    fontWeight: 800,
                                                    color:
                                                        rank === 1
                                                            ? '#f5c542'
                                                            : rank === 2
                                                                ? '#cbd5e1'
                                                                : rank === 3
                                                                    ? '#f97316'
                                                                    : '#64748b',
                                                }}
                                            >
                                                {isTop3 ? <Medal size={18} style={{ verticalAlign: 'middle' }} /> : `#${rank}`}
                                            </span>
                                            <div>
                                                <div style={{ fontWeight: 700, color: '#f8fafc' }}>
                                                    {item.username || `Joueur #${rank}`}
                                                </div>
                                                <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>
                                                    Niveau {item.level ?? 1}
                                                    {typeof item.completedStages === 'number'
                                                        ? ` · ${item.completedStages} étapes`
                                                        : ''}
                                                </div>
                                            </div>
                                        </div>

                                        <div style={{ textAlign: 'right' }}>
                                            <div style={{ color: '#f5c542', fontWeight: 800 }}>{xpValue} XP</div>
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