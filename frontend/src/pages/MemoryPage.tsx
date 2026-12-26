import { useEffect, useMemo, useState, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Eye, Lock, RotateCcw, Sparkles, Trophy, Trees, XCircle } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useCityStatus } from '../hooks/useCityStatus';
import { LockedZone } from '../components/LockedZone';
import { GameRating } from '../components/GameRating';

interface MemoryPair {
    a: string;
    b: string;
}

interface MemoryPlateauResponse {
    theme?: string;
    paires?: MemoryPair[];
    timeLimit?: number;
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
    const [timeLeft, setTimeLeft] = useState(90);
    const [finished, setFinished] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [serverResult, setServerResult] = useState<{ score?: number; xpEarned?: number; passed?: boolean } | null>(null);
    const [plateauNum, setPlateauNum] = useState(1);
    const [loadingPlateau, setLoadingPlateau] = useState(false);
    const submittedRef = useRef(false);
    const loadSeq = useRef(0);
    const hasLoaded = useRef(false);
    const prevZoneStatus = useRef<string | null>(null);
    // Paires cumulées sur TOUS les plateaux de la partie (soumises au timeout)
    const accMatchedRef = useRef(0);
    const { status: zoneStatus } = useCityStatus('MEMORY');

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    // Tire un nouveau plateau IA et l'applique (sauf si un chargement plus
    // récent a déjà pris le relais — anti-chevauchement).
    // @returns la durée totale de la partie si le serveur l'indique.
    const fetchNewDeck = async (isLatest: () => boolean): Promise<number | null> => {
        if (isGuest) {
            if (!isLatest()) return null;
            setTheme('Aperçu Forêt');
            setDeck(buildDeck(FALLBACK_PAIRS));
            return null;
        }

        const fetchPlateau = () =>
            apiFetch<MemoryPlateauResponse>('/solo/memory/plateau');

        try {
            let data: MemoryPlateauResponse | null = null;
            try {
                data = await fetchPlateau();
            } catch {
                // L'IA peut être lente/en pause : une seconde tentative
                // avant de retomber sur le plateau de secours.
                await new Promise((r) => setTimeout(r, 1500));
                data = await fetchPlateau().catch(() => null);
            }
            if (!isLatest()) return null;
            // 8 paires minimum : le backend exige 8 paires retournées
            // pour valider la forêt — un plateau plus petit ne pourrait
            // jamais faire gagner la partie.
            const pairs = Array.isArray(data?.paires) && data.paires.length >= 8 ? data.paires : FALLBACK_PAIRS;
            setTheme(data?.theme || 'Forêt des savoirs');
            setDeck(buildDeck(pairs));
            return typeof data?.timeLimit === 'number' && data.timeLimit > 0 ? data.timeLimit : null;
        } catch {
            if (!isLatest()) return null;
            setTheme('Forêt des savoirs');
            setDeck(buildDeck(FALLBACK_PAIRS));
            return null;
        }
    };

    // « Nouveau plateau » / « Rejouer » : nouvelle partie complète —
    // chrono, essais et paires repartent à zéro.
    const loadPlateau = async () => {
        const seq = ++loadSeq.current;
        const isLatest = () => seq === loadSeq.current;
        setFlipped([]);
        setMatched([]);
        setAttempts(0);
        setSeconds(0);
        setTimeLeft(90);
        setFinished(false);
        setServerResult(null);
        setPlateauNum(1);
        submittedRef.current = false;
        accMatchedRef.current = 0;
        setLoadingPlateau(true);
        try {
            const timeLimit = await fetchNewDeck(isLatest);
            // Nouvelle partie : la durée totale vient du serveur
            // (challenge.timeLimit, réglable par l'admin).
            if (timeLimit != null && isLatest()) setTimeLeft(timeLimit);
        } finally {
            if (isLatest()) setLoadingPlateau(false);
        }
    };

    // Plateau RÉSOLU : on enchaîne sur le suivant SANS toucher au chrono
    // ni aux compteurs — la partie se termine uniquement à 0 s.
    const loadNextPlateau = async () => {
        const seq = ++loadSeq.current;
        const isLatest = () => seq === loadSeq.current;
        setFlipped([]);
        setMatched([]);
        setFinished(false);
        setServerResult(null);
        setPlateauNum((n) => n + 1);
        submittedRef.current = false;
        setLoadingPlateau(true);
        try {
            await fetchNewDeck(isLatest);
        } finally {
            if (isLatest()) setLoadingPlateau(false);
        }
    };

    useEffect(() => {
        if (zoneStatus === 'LOCKED') {
            prevZoneStatus.current = 'LOCKED';
            return;
        }
        // Un seul chargement automatique : le StrictMode monte l'effet
        // deux fois en dev — sans ce garde, deux plateaux IA différents
        // s'affichaient et le second écrasait le premier en pleine partie.
        const doitCharger = !hasLoaded.current || prevZoneStatus.current === 'LOCKED';
        prevZoneStatus.current = zoneStatus;
        if (doitCharger) {
            hasLoaded.current = true;
            loadPlateau();
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [isGuest, zoneStatus]);

    useEffect(() => {
        if (isGuest || finished) return;
        const timer = window.setInterval(() => {
            setSeconds((s) => s + 1);
            setTimeLeft((t) => {
                if (t <= 1) {
                    window.clearInterval(timer);
                    setFinished(true);
                    return 0;
                }
                return t - 1;
            });
        }, 1000);
        return () => window.clearInterval(timer);
    }, [isGuest, finished]);

    // Temps écoulé : la partie compte quand même — on enregistre le score
    // partiel (avant, un timeout ne créait aucune tentative).
    useEffect(() => {
        if (!finished || isGuest || submittedRef.current) return;
        submittedRef.current = true;
        submitScore(attempts, seconds, accMatchedRef.current);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [finished]);

    // Le plateau ne change JAMAIS tout seul : uniquement via les boutons
    // « Nouveau plateau » / « Rejouer », ou automatiquement quand le
    // plateau est entièrement résolu (chrono conservé).

    const totalPairs = deck.length / 2;

    const submitScore = async (finalAttempts: number, finalSeconds: number, matchedCount: number) => {
        if (isGuest) return;
        setSubmitting(true);
        try {
            const res = await apiFetch<{ score?: number; xpEarned?: number; passed?: boolean }>('/solo/memory/submit', {
                method: 'POST',
                body: JSON.stringify({
                    attempts: Math.max(6, finalAttempts),
                    timeSeconds: Math.max(10, Math.min(3600, finalSeconds)),
                    matchedPairs: matchedCount,
                }),
            });
            setServerResult(res ?? {});
            await refreshUser();
            if (res?.passed) {
                toast.success('Forêt validée — défi gagné !');
            } else {
                toast.error('Défi échoué — réessaie pour gagner !');
            }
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
                    // Plateau résolu : on cumule les paires et on enchaîne
                    // sur le plateau suivant — la partie finit à 0 s.
                    accMatchedRef.current += totalPairs;
                    toast.success(`Plateau ${plateauNum} réussi — plateau suivant !`);
                    loadNextPlateau();
                }
            } else {
                window.setTimeout(() => {
                    setFlipped([]);
                }, 700);
            }
        }
    };

    const progressPct = totalPairs > 0 ? Math.min(88, 8 + (matched.length / totalPairs) * 80) : 10;

    if (zoneStatus === 'LOCKED') {
        return (
            <LockedZone
                title="Forêt Memory"
                subtitle="Cette forêt s'ouvre après avoir terminé le défi précédent de la ville."
                accentColor="#4ade80"
                prerequisite="le Quiz de la Bibliothèque"
            />
        );
    }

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
                            Plateau {plateauNum} · Paires : {matched.length} / {totalPairs} · Essais : {attempts} · ⏱️ {timeLeft}s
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
                        disabled={loadingPlateau}
                        className="mc-btn-secondary"
                        style={{ position: 'absolute', top: 14, right: 14, display: 'inline-flex', alignItems: 'center', gap: 6, opacity: loadingPlateau ? 0.6 : 1 }}
                    >
                        <RotateCcw size={15} className={loadingPlateau ? 'mc-spin' : undefined} />
                        {loadingPlateau ? 'Chargement…' : 'Nouveau plateau'}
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
                        {serverResult?.passed ? (
                            <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        ) : (
                            <XCircle size={44} color="#f87171" style={{ margin: '0 auto 0.75rem' }} />
                        )}
                        <h2 style={{ margin: '0 0 0.5rem', color: serverResult?.passed ? '#4ade80' : '#f87171' }}>
                            {serverResult?.passed ? '🎉 Défi réussi — GAGNÉ !' : '❌ Défi échoué'}
                        </h2>
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Plateaux réussis : <strong style={{ color: '#4ade80' }}>{Math.max(0, plateauNum - 1)}</strong>
                            {' · '}Score : <strong style={{ color: '#f5c542' }}>{serverResult?.score ?? 0}</strong>
                            {typeof serverResult?.xpEarned === 'number' && serverResult.xpEarned > 0 && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{serverResult.xpEarned} XP</strong></>
                            )}
                        </p>
                        {serverResult && !serverResult.passed && (
                            <p style={{ color: '#94a3b8', fontSize: '0.88rem', marginTop: 6 }}>
                                Réessaie pour débloquer la suite de la Forêt.
                            </p>
                        )}
                        <GameRating gameType="MEMORY" />
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={loadPlateau} disabled={loadingPlateau}>
                                {loadingPlateau ? 'Chargement…' : 'Rejouer'}
                            </button>
                            {/* Niveau suivant : Laboratoire Objets Cachés & Puzzle (uniquement si réussi) */}
                            {serverResult?.passed && (
                                <Link to="/solo/enigmes" className="mc-btn" style={{ background: 'linear-gradient(135deg, #22c55e, #16a34a)' }}>
                                    Niveau suivant : Laboratoire
                                </Link>
                            )}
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