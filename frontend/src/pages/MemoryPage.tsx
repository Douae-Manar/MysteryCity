import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Eye, Lock, RotateCcw, Sparkles, Trophy, Trees } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface MemoryPair {
    a: string;
    b: string;
}

interface MemoryPlateauResponse {
    theme?: string;
    paires?: MemoryPair[];
}

interface CardItem {
    uid: string;
    pairId: number;
    label: string;
    side: 'a' | 'b';
}

const FALLBACK_PAIRS: MemoryPair[] = [
    { a: 'HTML', b: 'Structure web' },
    { a: 'CSS', b: 'Mise en forme' },
    { a: 'SQL', b: 'Base de données' },
    { a: 'HTTP', b: 'Protocole web' },
    { a: 'JSON', b: 'Format données' },
    { a: 'JVM', b: 'Machine Java' },
    { a: 'REST', b: 'API stateless' },
    { a: 'Git', b: 'Versioning' },
];

const AVATAR_MAP: Record<string, { label: string; src: string }> = {
    avatar_01: { label: 'Aventurier', src: '/avatar_01.png' },
    avatar_02: { label: 'Explorateur', src: '/avatar_02.png' },
    avatar_03: { label: 'Érudite', src: '/avatar_03.png' },
    avatar_04: { label: 'Détective', src: '/avatar_04.png' },
    avatar_05: { label: 'Scientifique', src: '/avatar_05.png' },
    avatar_06: { label: 'Stratège', src: '/avatar_06.png' },
};

function buildDeck(pairs: MemoryPair[]): CardItem[] {
    const cards: CardItem[] = [];
    pairs.forEach((p, idx) => {
        cards.push({ uid: `${idx}-a`, pairId: idx, label: p.a, side: 'a' });
        cards.push({ uid: `${idx}-b`, pairId: idx, label: p.b, side: 'b' });
    });
    for (let i = cards.length - 1; i > 0; i--) {
        const j = Math.floor(Math.random() * (i + 1));
        [cards[i], cards[j]] = [cards[j], cards[i]];
    }
    return cards;
}

export function MemoryPage() {
    const { isGuest, refreshUser } = useAuth();
    const navigate = useNavigate();

    const [theme, setTheme] = useState('Forêt des concepts');
    const [deck, setDeck] = useState<CardItem[]>(() => buildDeck(FALLBACK_PAIRS));
    const [flipped, setFlipped] = useState<string[]>([]);
    const [matched, setMatched] = useState<number[]>([]);
    const [attempts, setAttempts] = useState(0);
    const [seconds, setSeconds] = useState(0);
    const [finished, setFinished] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [serverResult, setServerResult] = useState<{ score?: number; xpEarned?: number } | null>(null);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    const loadPlateau = async () => {
        setFlipped([]);
        setMatched([]);
        setAttempts(0);
        setSeconds(0);
        setFinished(false);
        setServerResult(null);

        if (isGuest) {
            setTheme('Aperçu Forêt');
            setDeck(buildDeck(FALLBACK_PAIRS));
            return;
        }

        try {
            const data = await apiFetch<MemoryPlateauResponse>('/solo/memory/plateau');
            const pairs = Array.isArray(data?.paires) && data.paires.length >= 6 ? data.paires : FALLBACK_PAIRS;
            setTheme(data?.theme || 'Forêt des savoirs');
            setDeck(buildDeck(pairs));
        } catch {
            setTheme('Forêt des savoirs');
            setDeck(buildDeck(FALLBACK_PAIRS));
        }
    };

    useEffect(() => {
        loadPlateau();
    }, [isGuest]);

    useEffect(() => {
        if (isGuest || finished) return;
        const timer = window.setInterval(() => {
            setSeconds((s) => s + 1);
        }, 1000);
        return () => window.clearInterval(timer);
    }, [isGuest, finished]);

    const totalPairs = deck.length / 2;

    const submitScore = async (finalAttempts: number, finalSeconds: number) => {
        if (isGuest) return;
        setSubmitting(true);
        try {
            const res = await apiFetch<{ score?: number; xpEarned?: number }>('/solo/memory/submit', {
                method: 'POST',
                body: JSON.stringify({
                    attempts: Math.max(6, finalAttempts),
                    timeSeconds: Math.max(10, Math.min(3600, finalSeconds)),
                }),
            });
            setServerResult(res ?? {});
            await refreshUser();
            toast.success('Forêt validée !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur soumission Memory');
        } finally {
            setSubmitting(false);
        }
    };

    const handleFlip = (card: CardItem) => {
        if (isGuest || finished || submitting) return;
        if (flipped.includes(card.uid) || matched.includes(card.pairId)) return;
        if (flipped.length === 2) return;

        const nextFlipped = [...flipped, card.uid];
        setFlipped(nextFlipped);

        if (nextFlipped.length === 2) {
            const first = deck.find((c) => c.uid === nextFlipped[0]);
            const second = deck.find((c) => c.uid === nextFlipped[1]);
            const nextAttempts = attempts + 1;
            setAttempts(nextAttempts);

            if (first && second && first.pairId === second.pairId && first.side !== second.side) {
                const nextMatched = [...matched, first.pairId];
                setMatched(nextMatched);
                setFlipped([]);

                if (nextMatched.length === totalPairs) {
                    setFinished(true);
                    submitScore(nextAttempts, seconds);
                }
            } else {
                window.setTimeout(() => {
                    setFlipped([]);
                }, 700);
            }
        }
    };

    const progressPct = totalPairs > 0 ? Math.min(88, 8 + (matched.length / totalPairs) * 80) : 10;

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 14, 18, 0.72), rgba(6, 14, 18, 0.9)), url('/06_fond_foret.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 980, margin: '0 auto' }}>
                <div style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#4ade80', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#4ade80', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(7,18,16,0.8)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(74,222,128,0.4)' }}>
                        <Trees size={15} /> FORÊT · MEMORY
                    </div>
                </div>

                <div
                    className="mc-card"
                    style={{
                        position: 'relative',
                        height: 195,
                        marginBottom: '1.5rem',
                        overflow: 'hidden',
                        backgroundImage: `linear-gradient(to top, rgba(6,16,14,0.85), rgba(6,16,14,0.25)), url('/06_fond_foret.png')`,
                        backgroundSize: 'cover',
                        backgroundPosition: 'center',
                    }}
                >
                    <div style={{ position: 'absolute', top: 14, left: 16 }}>
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>{theme}</h1>
                        <p style={{ margin: '0.2rem 0 0', color: '#dcfce7', fontSize: '0.9rem' }}>
                            Paires : {matched.length} / {totalPairs} · Essais : {attempts} · Temps : {seconds}s
                        </p>
                    </div>

                    <div style={{ position: 'absolute', left: '6%', right: '6%', bottom: 22, height: 6, borderRadius: 999, background: 'rgba(255,255,255,0.22)' }}>
                        <div style={{ width: `${progressPct}%`, height: '100%', borderRadius: 999, background: 'linear-gradient(90deg, #22c55e, #f5c542)', transition: 'width 0.4s ease' }} />
                    </div>

                    <div style={{ position: 'absolute', bottom: 24, left: `${progressPct}%`, transform: 'translateX(-50%)', transition: 'left 0.5s ease' }}>
                        <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 84, height: 84, objectFit: 'contain' }} />
                    </div>

                    <button
                        type="button"
                        onClick={loadPlateau}
                        className="mc-btn-secondary"
                        style={{ position: 'absolute', top: 14, right: 14, display: 'inline-flex', alignItems: 'center', gap: 6 }}
                    >
                        <RotateCcw size={15} /> Nouveau plateau
                    </button>
                </div>

                {isGuest ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(7,16,20,0.92)' }}>
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Forêt Memory</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            Connectez-vous pour retourner les cartes et enregistrer votre score.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                ) : finished ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(7,16,20,0.92)' }}>
                        <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        <h2 style={{ margin: '0 0 0.5rem' }}>Forêt traversée</h2>
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{serverResult?.score ?? 0}</strong>
                            {typeof serverResult?.xpEarned === 'number' && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{serverResult.xpEarned} XP</strong></>
                            )}
                        </p>
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={loadPlateau}>
                                Rejouer
                            </button>
                            <Link to="/city" className="mc-btn-secondary">
                                Retour à la ville
                            </Link>
                        </div>
                    </div>
                ) : (
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(150px, 1fr))', gap: '0.85rem' }}>
                        {deck.map((card) => {
                            const isOpen = flipped.includes(card.uid) || matched.includes(card.pairId);
                            const isDone = matched.includes(card.pairId);
                            return (
                                <button
                                    key={card.uid}
                                    type="button"
                                    onClick={() => handleFlip(card)}
                                    style={{
                                        minHeight: 108,
                                        padding: '0.9rem',
                                        borderRadius: 14,
                                        border: isDone
                                            ? '2px solid #4ade80'
                                            : isOpen
                                                ? '2px solid #f5c542'
                                                : '1px solid rgba(148,163,184,0.35)',
                                        background: isDone
                                            ? 'rgba(20, 83, 45, 0.85)'
                                            : isOpen
                                                ? 'rgba(15, 23, 42, 0.94)'
                                                : 'rgba(10, 28, 24, 0.88)',
                                        color: '#f8fafc',
                                        fontWeight: 700,
                                        fontSize: '0.92rem',
                                        cursor: 'pointer',
                                        display: 'flex',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        textAlign: 'center',
                                    }}
                                >
                                    {isOpen ? card.label : <Sparkles size={22} color="#4ade80" />}
                                </button>
                            );
                        })}
                    </div>
                )}
            </div>
        </div>
    );
}