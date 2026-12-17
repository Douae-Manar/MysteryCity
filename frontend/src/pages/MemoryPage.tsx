import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Brain, RotateCcw, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface MemoryCardItem {
    uid: string;
    pairId: string;
    label: string;
    flipped: boolean;
    matched: boolean;
}

interface MemorySubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
}

const SYMBOLS = ['🔮', '🗝️', '🦉', '📜', '🌙', '⚗️', '🧭', '🕯️'];

function buildDeck(pairs?: Array<{ id?: string | number; symbol?: string; label?: string }>): MemoryCardItem[] {
    const sourcePairs =
        Array.isArray(pairs) && pairs.length >= 2
            ? pairs.slice(0, 8).map((p, idx) => ({
                pairId: String(p.id ?? idx),
                label: p.symbol || p.label || SYMBOLS[idx % SYMBOLS.length],
            }))
            : SYMBOLS.slice(0, 6).map((sym, idx) => ({
                pairId: `sym-${idx}`,
                label: sym,
            }));

    const duplicated = [...sourcePairs, ...sourcePairs].map((item, idx) => ({
        uid: `${item.pairId}-${idx}-${Math.random().toString(36).slice(2, 6)}`,
        pairId: item.pairId,
        label: item.label,
        flipped: false,
        matched: false,
    }));

    return duplicated.sort(() => Math.random() - 0.5);
}

export function MemoryPage() {
    const { refreshUser } = useAuth();
    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [cards, setCards] = useState<MemoryCardItem[]>([]);
    const [selectedUids, setSelectedUids] = useState<string[]>([]);
    const [moves, setMoves] = useState(0);
    const [seconds, setSeconds] = useState(0);
    const [playing, setPlaying] = useState(false);
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<MemorySubmitResponse | null>(null);

    const startMemory = async () => {
        setLoading(true);
        setResult(null);
        setMoves(0);
        setSeconds(0);
        setSelectedUids([]);
        setPlaying(false);

        try {
            const data = await apiFetch<any>('/memory/start', {
                method: 'POST',
                body: JSON.stringify({}),
            });
            setSessionId(data?.attemptId ?? data?.sessionId ?? null);
            const rawPairs = Array.isArray(data?.pairs)
                ? data.pairs
                : Array.isArray(data?.cards)
                    ? data.cards
                    : undefined;
            setCards(buildDeck(rawPairs));
        } catch (err) {
            if (err instanceof ApiError && err.status >= 500) {
                toast.info('Mode Memory local activé en attendant la réponse serveur.');
            }
            setCards(buildDeck());
        } finally {
            setPlaying(true);
            setLoading(false);
        }
    };

    useEffect(() => {
        startMemory();
    }, []);

    useEffect(() => {
        if (!playing) return;
        const id = window.setInterval(() => {
            setSeconds((s) => s + 1);
        }, 1000);
        return () => clearInterval(id);
    }, [playing]);

    const finishGame = async (finalMoves: number, finalSeconds: number) => {
        setPlaying(false);
        setSubmitting(true);
        const computedScore = Math.max(50, 500 - finalMoves * 10 - finalSeconds * 2);

        try {
            const res = await apiFetch<MemorySubmitResponse>('/memory/submit', {
                method: 'POST',
                body: JSON.stringify({
                    sessionId,
                    attemptId: sessionId,
                    moves: finalMoves,
                    durationSeconds: finalSeconds,
                    score: computedScore,
                }),
            });
            setResult({
                score: res?.score ?? computedScore,
                xpEarned: res?.xpEarned,
                passed: res?.passed ?? true,
            });
            await refreshUser();
            toast.success('Toutes les paires sont trouvées !');
        } catch {
            setResult({ score: computedScore, passed: true });
            toast.success('Partie Memory terminée !');
        } finally {
            setSubmitting(false);
        }
    };

    const handleCardClick = (uid: string) => {
        if (!playing || submitting || selectedUids.length >= 2) return;
        const target = cards.find((c) => c.uid === uid);
        if (!target || target.flipped || target.matched) return;

        const nextCards = cards.map((c) => (c.uid === uid ? { ...c, flipped: true } : c));
        const nextSelected = [...selectedUids, uid];
        setCards(nextCards);
        setSelectedUids(nextSelected);

        if (nextSelected.length === 2) {
            const nextMoves = moves + 1;
            setMoves(nextMoves);

            const [firstUid, secondUid] = nextSelected;
            const firstCard = nextCards.find((c) => c.uid === firstUid);
            const secondCard = nextCards.find((c) => c.uid === secondUid);

            if (firstCard && secondCard && firstCard.pairId === secondCard.pairId) {
                const matchedCards = nextCards.map((c) =>
                    c.uid === firstUid || c.uid === secondUid ? { ...c, matched: true } : c
                );
                setCards(matchedCards);
                setSelectedUids([]);

                if (matchedCards.every((c) => c.matched)) {
                    finishGame(nextMoves, seconds);
                }
            } else {
                window.setTimeout(() => {
                    setCards((prev) =>
                        prev.map((c) =>
                            c.uid === firstUid || c.uid === secondUid ? { ...c, flipped: false } : c
                        )
                    );
                    setSelectedUids([]);
                }, 700);
            }
        }
    };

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
                    overflow: 'hidden',
                    marginBottom: '1.5rem',
                    position: 'relative',
                    minHeight: 155,
                    display: 'flex',
                    alignItems: 'flex-end',
                }}
            >
                <img
                    src="/images/06_fond_foret.png"
                    alt="Forêt du Memory"
                    style={{
                        position: 'absolute',
                        inset: 0,
                        width: '100%',
                        height: '100%',
                        objectFit: 'cover',
                        opacity: 0.42,
                    }}
                />
                <div
                    style={{
                        position: 'relative',
                        padding: '1.4rem',
                        width: '100%',
                        background: 'linear-gradient(transparent, rgba(7,11,25,0.92))',
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        flexWrap: 'wrap',
                        gap: '1rem',
                    }}
                >
                    <div>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                            <Brain size={16} /> FORÊT · NIVEAU 1
                        </div>
                        <h1 style={{ margin: '0.25rem 0 0', fontSize: '1.75rem' }}>Memory Mystique</h1>
                    </div>

                    <div style={{ display: 'flex', alignItems: 'center', gap: '1rem', fontSize: '0.92rem' }}>
                        <span>Coups : <strong>{moves}</strong></span>
                        <span>Temps : <strong style={{ color: '#f5c542' }}>{seconds}s</strong></span>
                        <button
                            type="button"
                            className="mc-btn-secondary"
                            onClick={startMemory}
                            disabled={loading}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0.45rem 0.8rem' }}
                        >
                            <RotateCcw size={15} /> Recommencer
                        </button>
                    </div>
                </div>
            </div>

            {!result ? (
                <div className="mc-card" style={{ padding: '1.5rem' }}>
                    <div
                        style={{
                            display: 'grid',
                            gridTemplateColumns: 'repeat(auto-fit, minmax(115px, 1fr))',
                            gap: '0.9rem',
                        }}
                    >
                        {cards.map((card) => {
                            const revealed = card.flipped || card.matched;
                            return (
                                <button
                                    key={card.uid}
                                    type="button"
                                    onClick={() => handleCardClick(card.uid)}
                                    style={{
                                        height: 110,
                                        borderRadius: 12,
                                        border: card.matched
                                            ? '1px solid rgba(34, 197, 94, 0.7)'
                                            : revealed
                                                ? '1px solid rgba(245, 197, 66, 0.7)'
                                                : '1px solid rgba(148, 163, 184, 0.25)',
                                        background: card.matched
                                            ? 'rgba(34, 197, 94, 0.16)'
                                            : revealed
                                                ? 'rgba(30, 41, 59, 0.95)'
                                                : 'rgba(15, 23, 42, 0.85)',
                                        color: '#f8fafc',
                                        fontSize: revealed ? '2rem' : '1.2rem',
                                        fontWeight: 700,
                                        cursor: revealed ? 'default' : 'pointer',
                                        transition: 'transform 0.2s ease, background 0.2s ease',
                                    }}
                                >
                                    {revealed ? card.label : '✦'}
                                </button>
                            );
                        })}
                    </div>
                </div>
            ) : (
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                    <Trophy size={42} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                    <h2 style={{ margin: '0 0 0.5rem' }}>Mémoire accomplie !</h2>
                    <p style={{ color: '#cbd5e1', fontSize: '1.05rem' }}>
                        Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong> · {moves} coups en {seconds}s
                        {typeof result.xpEarned === 'number' && (
                            <> · <strong style={{ color: '#22c55e' }}>+{result.xpEarned} XP</strong></>
                        )}
                    </p>

                    <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.5rem', flexWrap: 'wrap' }}>
                        <button type="button" className="mc-btn" onClick={startMemory}>
                            Rejouer
                        </button>
                        <Link to="/city" className="mc-btn-secondary">
                            Retourner à la ville
                        </Link>
                    </div>
                </div>
            )}
        </div>
    );
}