import { useCallback, useEffect, useMemo, useRef, useState, type ReactElement } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, CheckCircle2, Eye, Flame, Lock, Shield, Sparkles, Skull, Trophy, XCircle, XOctagon } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useCityStatus } from '../hooks/useCityStatus';
import { LockedZone } from '../components/LockedZone';
import { GameRating } from '../components/GameRating';

// Règles serveur (ArenaService) : bouclier +7, cristal +12, piège -10.
// La durée est chargée depuis le défi (challenge.timeLimit, réglable par
// l'admin) — 30 s par défaut, bornée à 60 s (contrôle anti-triche serveur).
const GAME_SECONDS = 30;
const GAME_SECONDS_MAX = 60;
const TARGET_LIFETIME_MS = 1500;
const SPAWN_INTERVAL_MS = 420;

type TargetType = 'shield' | 'crystal' | 'trap';

interface ArenaTarget {
    id: number;
    type: TargetType;
    x: number; // % de la largeur
    y: number; // % de la hauteur
    bornAt: number;
}

interface ArenaSubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
    success?: boolean;
    detail?: string;
    message?: string;
}

const AVATAR_MAP: Record<string, { label: string; src: string }> = {
    avatar_01: { label: 'Aventurier', src: '/avatar_01.png' },
    avatar_02: { label: 'Explorateur', src: '/avatar_02.png' },
    avatar_03: { label: 'Érudite', src: '/avatar_03.png' },
    avatar_04: { label: 'Détective', src: '/avatar_04.png' },
    avatar_05: { label: 'Scientifique', src: '/avatar_05.png' },
    avatar_06: { label: 'Stratège', src: '/avatar_06.png' },
};

const TARGET_STYLE: Record<TargetType, { icon: ReactElement; bg: string; border: string; label: string; points: number }> = {
    shield: {
        icon: <Shield size={26} color="#fbbf24" />,
        bg: 'radial-gradient(circle at 35% 30%, rgba(251,191,36,0.95), rgba(180,83,9,0.9))',
        border: '2px solid #fde68a',
        label: 'Bouclier',
        points: 7,
    },
    crystal: {
        icon: <Sparkles size={26} color="#67e8f9" />,
        bg: 'radial-gradient(circle at 35% 30%, rgba(103,232,249,0.95), rgba(8,145,178,0.9))',
        border: '2px solid #a5f3fc',
        label: 'Cristal',
        points: 12,
    },
    trap: {
        icon: <Skull size={26} color="#fca5a5" />,
        bg: 'radial-gradient(circle at 35% 30%, rgba(248,113,113,0.95), rgba(127,29,29,0.9))',
        border: '2px solid #fecaca',
        label: 'PIÈGE',
        points: -10,
    },
};

function randomType(): TargetType {
    const r = Math.random();
    if (r < 0.55) return 'shield';
    if (r < 0.85) return 'crystal';
    return 'trap';
}

export function ArenaPage() {
    const { isGuest, refreshUser } = useAuth();
    const navigate = useNavigate();

    const [phase, setPhase] = useState<'ready' | 'playing' | 'done'>('ready');
    const [targets, setTargets] = useState<ArenaTarget[]>([]);
    const [secondsLeft, setSecondsLeft] = useState(GAME_SECONDS);
    // Durée effective de la partie (challenge.timeLimit admin, 10-60 s)
    const gameSecondsRef = useRef(GAME_SECONDS);
    const [shieldsHit, setShieldsHit] = useState(0);
    const [crystalsHit, setCrystalsHit] = useState(0);
    const [trapsHit, setTrapsHit] = useState(0);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<ArenaSubmitResponse | null>(null);
    const { status: zoneStatus } = useCityStatus('ARENA');

    const idRef = useRef(0);
    const startRef = useRef(0);
    const arenaRef = useRef<HTMLDivElement | null>(null);
    // Refs miroirs des compteurs (lecture fiable dans la boucle de jeu)
    const shieldsHitRef = useRef(0);
    const crystalsHitRef = useRef(0);
    const trapsHitRef = useRef(0);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    // Durée de l'épreuve : challenge.timeLimit de l'Arène (admin → Règles).
    useEffect(() => {
        if (isGuest) return;
        apiFetch<Array<{ timeLimit?: number | null }>>('/solo/challenges?location=ARENE')
            .then((chs) => {
                const tl = chs?.[0]?.timeLimit;
                if (typeof tl === 'number' && tl >= 10) {
                    gameSecondsRef.current = Math.min(GAME_SECONDS_MAX, tl);
                }
            })
            .catch(() => { /* défaut 30 s */ });
    }, [isGuest]);

    const submitResult = useCallback(
        async (shields: number, crystals: number, traps: number, elapsed: number) => {
            if (submitting) return;
            setSubmitting(true);
            try {
                const res = await apiFetch<ArenaSubmitResponse>('/solo/arena/submit', {
                    method: 'POST',
                    body: JSON.stringify({
                        shieldsHit: shields,
                        crystalsHit: crystals,
                        trapsHit: traps,
                        timeSeconds: Math.max(5, Math.min(60, Math.round(elapsed))),
                    }),
                });
                setResult(res ?? {});
                await refreshUser();
                if (res?.passed ?? res?.success) {
                    toast.success('Arène réussie — défi gagné !');
                } else {
                    toast.error('Arène échouée — réessaie !');
                }
            } catch (err) {
                toast.error(err instanceof ApiError ? err.message : 'Erreur soumission Arène.');
            } finally {
                setSubmitting(false);
                setPhase('done');
            }
        },
        [submitting, refreshUser]
    );

    const startGame = useCallback(() => {
        if (isGuest) return;
        idRef.current = 0;
        startRef.current = Date.now();
        shieldsHitRef.current = 0;
        crystalsHitRef.current = 0;
        trapsHitRef.current = 0;
        setTargets([]);
        setShieldsHit(0);
        setCrystalsHit(0);
        setTrapsHit(0);
        setSecondsLeft(gameSecondsRef.current);
        setResult(null);
        setPhase('playing');
    }, [isGuest]);

    // Boucle de jeu : spawn + expiration + chrono
    useEffect(() => {
        if (phase !== 'playing') return;

        const spawnTimer = window.setInterval(() => {
            setTargets((prev) => {
                if (prev.length >= 7) return prev;
                const arena = arenaRef.current;
                const rect = arena?.getBoundingClientRect();
                const maxX = rect ? Math.max(5, 92 - (56 / Math.max(rect.width, 1)) * 100) : 88;
                const maxY = rect ? Math.max(5, 88 - (56 / Math.max(rect.height, 1)) * 100) : 82;
                const t: ArenaTarget = {
                    id: ++idRef.current,
                    type: randomType(),
                    x: 4 + Math.random() * maxX,
                    y: 6 + Math.random() * maxY,
                    bornAt: Date.now(),
                };
                return [...prev, t];
            });
        }, SPAWN_INTERVAL_MS);

        const tick = window.setInterval(() => {
            const now = Date.now();
            setTargets((prev) => prev.filter((t) => now - t.bornAt < TARGET_LIFETIME_MS));
            const elapsed = (now - startRef.current) / 1000;
            const left = Math.max(0, gameSecondsRef.current - Math.floor(elapsed));
            setSecondsLeft(left);
            if (elapsed >= gameSecondsRef.current) {
                window.clearInterval(tick);
                window.clearInterval(spawnTimer);
                const finalTargets = targets;
                // compteurs lus via refs pour éviter l'état stale
                setTargets([]);
                submitResult(shieldsHitRef.current, crystalsHitRef.current, trapsHitRef.current, elapsed);
                void finalTargets;
            }
        }, 100);

        return () => {
            window.clearInterval(spawnTimer);
            window.clearInterval(tick);
        };
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [phase]);

    useEffect(() => { shieldsHitRef.current = shieldsHit; }, [shieldsHit]);
    useEffect(() => { crystalsHitRef.current = crystalsHit; }, [crystalsHit]);
    useEffect(() => { trapsHitRef.current = trapsHit; }, [trapsHit]);

    const handleHit = (target: ArenaTarget) => {
        if (phase !== 'playing') return;
        setTargets((prev) => prev.filter((t) => t.id !== target.id));
        if (target.type === 'shield') setShieldsHit((v) => v + 1);
        else if (target.type === 'crystal') setCrystalsHit((v) => v + 1);
        else {
            setTrapsHit((v) => v + 1);
            toast.error('Piège ! -10 points', { duration: 900 });
        }
    };

    const finishEarly = () => {
        if (phase !== 'playing') return;
        const elapsed = (Date.now() - startRef.current) / 1000;
        setTargets([]);
        submitResult(shieldsHitRef.current, crystalsHitRef.current, trapsHitRef.current, elapsed);
    };

    const liveScore = Math.max(0, Math.min(100, shieldsHit * 7 + crystalsHit * 12 - trapsHit * 10));

    if (zoneStatus === 'LOCKED') {
        return (
            <LockedZone
                title="Arène des Réflexes"
                subtitle="Cette arène s'ouvre après avoir terminé les défis précédents de la ville."
                accentColor="#fb923c"
                prerequisite="le Laboratoire des Énigmes"
            />
        );
    }

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(18, 8, 6, 0.72), rgba(18, 8, 6, 0.9)), url('/07_fond_arene.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 960, margin: '0 auto' }}>
                <div style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#fb923c', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#fb923c', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(20,10,8,0.85)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(251,146,60,0.45)' }}>
                        <Flame size={15} /> ARÈNE · {phase === 'playing' ? secondsLeft + 's' : gameSecondsRef.current + 's'}
                    </div>
                </div>

                {isGuest ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(15,12,22,0.92)' }}>
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Arène</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            Connectez-vous pour affronter le chronomètre dans l&apos;Arène.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                ) : phase === 'done' && result ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(15,12,22,0.92)' }}>
                        {(result.passed ?? result.success) ? (
                            <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        ) : (
                            <XCircle size={44} color="#f87171" style={{ margin: '0 auto 0.75rem' }} />
                        )}
                        <h2 style={{ margin: '0 0 0.5rem', color: (result.passed ?? result.success) ? '#4ade80' : '#f87171' }}>
                            {(result.passed ?? result.success)
                                ? '🎉 Arène réussie — GAGNÉ !'
                                : '❌ Arène échouée'}
                        </h2>
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{result.score ?? liveScore}</strong>/100
                            {typeof result.xpEarned === 'number' && result.xpEarned > 0 && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{result.xpEarned} XP</strong></>
                            )}
                        </p>
                        <p style={{ color: '#94a3b8', fontSize: '0.9rem' }}>
                            {result.detail || result.message || `Boucliers: ${shieldsHit} · Cristaux: ${crystalsHit} · Pièges: ${trapsHit}`}
                        </p>
                        <GameRating gameType="ARENA" />
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={startGame}>Rejouer</button>
                            {/* Arène réussie → niveau suivant : Place du Traître (multijoueur) */}
                            {(result.passed ?? result.success) && (
                                <Link to="/multi/TRAITOR" className="mc-btn" style={{ background: 'linear-gradient(135deg, #22c55e, #16a34a)' }}>
                                    Niveau suivant : Place du Traître
                                </Link>
                            )}
                            <Link to="/city" className="mc-btn-secondary">
                                Retour à la ville
                            </Link>
                        </div>
                    </div>
                ) : phase === 'playing' ? (
                    <>
                        <div
                            ref={arenaRef}
                            className="mc-card"
                            style={{
                                position: 'relative',
                                height: 420,
                                marginBottom: '1.25rem',
                                overflow: 'hidden',
                                background: 'radial-gradient(ellipse at center, rgba(120,30,20,0.55), rgba(20,8,6,0.9) 75%)',
                                border: '1px solid rgba(251,146,60,0.35)',
                                cursor: 'crosshair',
                                userSelect: 'none',
                            }}
                        >
                            {/* Cibles */}
                            {targets.map((t) => {
                                const st = TARGET_STYLE[t.type];
                                const age = Date.now() - t.bornAt;
                                const fade = Math.min(1, Math.max(0, 1 - age / TARGET_LIFETIME_MS));
                                return (
                                    <button
                                        key={t.id}
                                        type="button"
                                        onClick={() => handleHit(t)}
                                        title={st.label}
                                        style={{
                                            position: 'absolute',
                                            left: `${t.x}%`,
                                            top: `${t.y}%`,
                                            width: 56,
                                            height: 56,
                                            borderRadius: '50%',
                                            background: st.bg,
                                            border: st.border,
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'center',
                                            cursor: 'pointer',
                                            opacity: 0.35 + fade * 0.65,
                                            transform: `scale(${0.7 + fade * 0.3})`,
                                            transition: 'opacity 0.1s, transform 0.1s',
                                            boxShadow: '0 4px 14px rgba(0,0,0,0.5)',
                                            padding: 0,
                                        }}
                                    >
                                        {st.icon}
                                    </button>
                                );
                            })}

                            {/* HUD */}
                            <div style={{ position: 'absolute', top: 12, left: 14, right: 14, display: 'flex', justifyContent: 'space-between', alignItems: 'center', pointerEvents: 'none' }}>
                                <div style={{ display: 'flex', gap: 10, fontSize: '0.85rem', fontWeight: 700 }}>
                                    <span style={{ color: '#fbbf24' }}>🛡 {shieldsHit}</span>
                                    <span style={{ color: '#67e8f9' }}>💎 {crystalsHit}</span>
                                    <span style={{ color: '#fca5a5' }}>💀 {trapsHit}</span>
                                </div>
                                <div style={{ color: '#f5c542', fontWeight: 800, fontSize: '1.05rem' }}>{liveScore} pts</div>
                            </div>

                            {/* Avatar du joueur */}
                            <div style={{ position: 'absolute', bottom: 14, left: '50%', transform: 'translateX(-50%)', pointerEvents: 'none' }}>
                                <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 72, height: 72, objectFit: 'contain', filter: 'drop-shadow(0 4px 8px rgba(0,0,0,0.6))' }} />
                            </div>
                        </div>

                        {/* Légende */}
                        <div className="mc-card" style={{ padding: '1rem 1.25rem', marginBottom: '1.25rem', display: 'flex', gap: '1.5rem', flexWrap: 'wrap', alignItems: 'center', background: 'rgba(15,12,22,0.92)', fontSize: '0.88rem' }}>
                            <span style={{ color: '#fbbf24', fontWeight: 700, display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                <Shield size={16} /> Bouclier +7
                            </span>
                            <span style={{ color: '#67e8f9', fontWeight: 700, display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                <Sparkles size={16} /> Cristal +12
                            </span>
                            <span style={{ color: '#fca5a5', fontWeight: 700, display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                <Skull size={16} /> Piège -10
                            </span>
                            <span style={{ color: '#94a3b8', marginLeft: 'auto' }}>
                                Touchez un maximum de boucliers et cristaux en {gameSecondsRef.current} s — évitez les pièges rouges !
                            </span>
                        </div>

                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn-secondary" disabled={submitting} onClick={finishEarly}>
                                <XOctagon size={16} style={{ marginRight: 6, verticalAlign: 'middle' }} />
                                {submitting ? 'Validation...' : 'Terminer la partie'}
                            </button>
                        </div>
                    </>
                ) : (
                    <div className="mc-card" style={{ padding: '2.5rem 2rem', textAlign: 'center', background: 'rgba(15,12,22,0.92)' }}>
                        <Flame size={52} color="#fb923c" style={{ margin: '0 auto 0.75rem' }} />
                        <h2 style={{ margin: '0 0 0.6rem' }}>Arène des Réflexes</h2>
                        <p style={{ color: '#cbd5e1', maxWidth: 560, margin: '0 auto 1.5rem', lineHeight: 1.55 }}>
                            {gameSecondsRef.current} secondes de frénésie : touchez les <strong style={{ color: '#fbbf24' }}>boucliers dorés</strong> (+7) et les{' '}
                            <strong style={{ color: '#67e8f9' }}>cristaux d&apos;azur</strong> (+12), mais fuyez les{' '}
                            <strong style={{ color: '#fca5a5' }}>pièges rouges</strong> (-10). Score maximum : 100, réussite à partir de 60.
                        </p>
                        <button type="button" className="mc-btn" onClick={startGame}>
                            <CheckCircle2 size={17} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Entrer dans l&apos;Arène
                        </button>
                    </div>
                )}
            </div>
        </div>
    );
}
