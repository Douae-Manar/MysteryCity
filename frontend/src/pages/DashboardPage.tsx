import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, Compass, History, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { apiFetch } from '../api/client';

interface AttemptItem {
    id: number;
    challengeTitle?: string;
    gameType?: string;
    score?: number;
    passed?: boolean;
    completedAt?: string;
}

type AuthUserCompat = {
    pseudo?: string;
    username?: string;
    level?: number;
    niveau?: number;
    totalXp?: number;
    xp?: number;
};

export function DashboardPage() {
    const { user, refreshUser } = useAuth();
    const [attempts, setAttempts] = useState<AttemptItem[]>([]);
    const [loadingAttempts, setLoadingAttempts] = useState(true);

    useEffect(() => {
        refreshUser();
        apiFetch<AttemptItem[]>('/attempts/me')
            .then((data) => setAttempts(Array.isArray(data) ? data : []))
            .catch(() => setAttempts([]))
            .finally(() => setLoadingAttempts(false));
    }, []);

    const u = user as AuthUserCompat | null;
    const pseudo = u?.pseudo || u?.username || 'Joueur';
    const level = u?.level ?? u?.niveau ?? 1;
    const xp = u?.totalXp ?? u?.xp ?? 0;
    const progressInLevel = xp % 200;
    const percent = Math.min(100, Math.round((progressInLevel / 200) * 100));

    return (
        <div style={{ maxWidth: 1100, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div
                className="mc-card"
                style={{
                    padding: '1.75rem',
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'center',
                    flexWrap: 'wrap',
                    gap: '1.25rem',
                    marginBottom: '1.5rem',
                }}
            >
                <div>
                    <h1 style={{ margin: '0 0 0.35rem', fontSize: '1.8rem' }}>
                        Bienvenue, <span style={{ color: '#f5c542' }}>{pseudo}</span>
                    </h1>
                    <p style={{ margin: 0, color: '#94a3b8' }}>
                        Niveau {level} · {xp} XP cumulés
                    </p>
                </div>

                <Link to="/city" className="mc-btn" style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                    <Compass size={18} /> Explorer la ville
                </Link>
            </div>

            <div className="mc-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 8 }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 6, fontWeight: 600 }}>
                        <Sparkles size={16} color="#f5c542" /> Progression vers le niveau {level + 1}
                    </span>
                    <span style={{ color: '#f5c542', fontWeight: 700 }}>{progressInLevel} / 200 XP</span>
                </div>
                <div
                    style={{
                        height: 12,
                        borderRadius: 999,
                        background: 'rgba(15, 23, 42, 0.95)',
                        overflow: 'hidden',
                        border: '1px solid rgba(245, 197, 66, 0.25)',
                    }}
                >
                    <div
                        style={{
                            width: `${percent}%`,
                            height: '100%',
                            background: 'linear-gradient(90deg, #f5c542, #38bdf8)',
                            transition: 'width 0.4s ease',
                        }}
                    />
                </div>
            </div>

            <div className="mc-card" style={{ padding: '1.5rem' }}>
                <h3 style={{ margin: '0 0 1rem', display: 'flex', alignItems: 'center', gap: 8 }}>
                    <History size={18} color="#f5c542" /> Historique récent des défis
                </h3>

                {loadingAttempts ? (
                    <p style={{ color: '#94a3b8' }}>Chargement de l&apos;historique...</p>
                ) : attempts.length === 0 ? (
                    <p style={{ color: '#94a3b8', margin: 0 }}>
                        Aucune partie enregistrée pour le moment. Lancez un défi depuis la ville !
                    </p>
                ) : (
                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem' }}>
                        {attempts.slice(0, 8).map((att) => (
                            <div
                                key={att.id}
                                style={{
                                    display: 'flex',
                                    justifyContent: 'space-between',
                                    alignItems: 'center',
                                    padding: '0.75rem 1rem',
                                    borderRadius: 10,
                                    background: 'rgba(9, 13, 28, 0.65)',
                                    border: '1px solid rgba(148, 163, 184, 0.16)',
                                }}
                            >
                                <div>
                                    <strong>{att.challengeTitle || att.gameType || `Partie #${att.id}`}</strong>
                                    {att.completedAt && (
                                        <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>{att.completedAt}</div>
                                    )}
                                </div>
                                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                                    <Award size={16} color={att.passed ? '#22c55e' : '#f5c542'} />
                                    <span style={{ fontWeight: 700 }}>{att.score ?? 0} pts</span>
                                </div>
                            </div>
                        ))}
                    </div>
                )}
            </div>
        </div>
    );
}