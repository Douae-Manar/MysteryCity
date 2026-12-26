import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, CheckCircle2, Eye, Lock, Search, Trophy, XCircle } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useCityStatus } from '../hooks/useCityStatus';
import { LockedZone } from '../components/LockedZone';
import { GameRating } from '../components/GameRating';

interface CacheObject {
    id: string;
    emoji: string;
    nom: string;
    x: number; // % de la largeur de la scène
    y: number; // % de la hauteur de la scène
}

interface PuzzleCell {
    emoji: string;
    nom: string;
}

interface StartResponse {
    sessionId: string;
    durationSeconds: number;
    objects: CacheObject[];
    // Carte puzzle générée par IA (9 cases emoji) — absente si l'IA est KO
    puzzle?: { theme?: string; cases: PuzzleCell[] };
}

interface AttemptResult {
    score?: number;
    xpEarned?: number;
    correctAnswers?: number;
    totalQuestions?: number;
    passed?: boolean;
    completed?: boolean;
    timeTaken?: number;
    detail?: string;
}

const SCENE_IMAGE = '/05_fond_laboratoire.png';
const PUZZLE_SIZE = 3; // grille 3×3 = 9 pièces
// Images du puzzle : une est tirée au sort à chaque partie
const PUZZLE_IMAGES = [
    '/09_objets_mystere.png',
    '/avatar_01.png',
    '/avatar_02.png',
    '/avatar_03.png',
    '/avatar_04.png',
    '/avatar_05.png',
    '/avatar_06.png',
    '/avatar_07.png',
    '/avatar_08.png',
    '/avatar_09.png',
    '/avatar_10.png',
];

/** Position CSS (background-position) de la tranche d'image pour une pièce. */
function pieceBg(piece: number): { backgroundPosition: string } {
    const col = piece % PUZZLE_SIZE;
    const row = Math.floor(piece / PUZZLE_SIZE);
    return { backgroundPosition: `${col * 50}% ${row * 50}%` };
}

export function LogicPage() {
    const { isGuest, refreshUser } = useAuth();
    const navigate = useNavigate();

    const [loading, setLoading] = useState(false);
    const [sessionId, setSessionId] = useState<string | null>(null);
    const [objects, setObjects] = useState<CacheObject[]>([]);
    const [foundIds, setFoundIds] = useState<Set<string>>(new Set());
    const [timeLeft, setTimeLeft] = useState(0);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<AttemptResult | null>(null);
    const [phase, setPhase] = useState<'hidden' | 'puzzle' | 'done'>('hidden');
    // Puzzle : grille (index de pièce par case, null = vide) + pièces en réserve
    const [puzzleGrid, setPuzzleGrid] = useState<(number | null)[]>(Array(PUZZLE_SIZE * PUZZLE_SIZE).fill(null));
    const [puzzleTray, setPuzzleTray] = useState<number[]>([]);
    const [selectedPiece, setSelectedPiece] = useState<number | null>(null);
    const [puzzleImage, setPuzzleImage] = useState(PUZZLE_IMAGES[0]);
    const lastPuzzleImageRef = useRef(PUZZLE_IMAGES[0]);
    // Carte puzzle IA : 9 cases emoji (null = repli sur les images statiques)
    const [puzzleCells, setPuzzleCells] = useState<PuzzleCell[] | null>(null);
    const [puzzleTheme, setPuzzleTheme] = useState<string>('');
    const puzzleSolvedRef = useRef(0);
    // Modèle du puzzle : visible 5 s au début de la phase puzzle puis masqué
    // — le joueur doit mémoriser l'image et reconstituer seul.
    const [modelVisible, setModelVisible] = useState(false);
    const [previewLeft, setPreviewLeft] = useState(5);
    const [hintObj, setHintObj] = useState<CacheObject | null>(null);
    const [hintsLeft, setHintsLeft] = useState(3);
    const startedRef = useRef(false);
    const sessionStartRef = useRef<number>(0);
    const { status: zoneStatus } = useCityStatus('LOGIC');

    const startGame = async () => {
        if (isGuest) return;
        setLoading(true);
        setResult(null);
        setObjects([]);
        setFoundIds(new Set());
        setSessionId(null);
        setPhase('hidden');
        setPuzzleGrid(Array(PUZZLE_SIZE * PUZZLE_SIZE).fill(null));
        setPuzzleTray([]);
        setSelectedPiece(null);
        puzzleSolvedRef.current = 0;
        setHintsLeft(3);
        setPuzzleCells(null);
        setPuzzleTheme('');
        try {
            const res = await apiFetch<StartResponse>('/solo/hiddenobjects/start', { method: 'POST' });
            setSessionId(res.sessionId);
            setObjects(res.objects ?? []);
            setPuzzleCells(res.puzzle?.cases?.length === PUZZLE_SIZE * PUZZLE_SIZE ? res.puzzle.cases : null);
            setPuzzleTheme(res.puzzle?.theme ?? '');
            setTimeLeft(res.durationSeconds ?? 60);
            sessionStartRef.current = Date.now();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de démarrer la partie.');
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (isGuest || startedRef.current || zoneStatus === 'LOADING' || zoneStatus === 'LOCKED') return;
        startedRef.current = true;
        startGame();
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [isGuest, zoneStatus]);

    // Modèle du puzzle : compte à rebours 5 s puis masquage définitif
    useEffect(() => {
        if (phase !== 'puzzle' || result || !modelVisible) return;
        if (previewLeft <= 0) {
            setModelVisible(false);
            return;
        }
        const t = setTimeout(() => setPreviewLeft((s) => s - 1), 1000);
        return () => clearTimeout(t);
    }, [phase, result, modelVisible, previewLeft]);

    // Minuteur — redémarre à chaque changement de phase : quand le chrono
    // des Objets Cachés expire (intervalle auto-nettoyé à 0), la transition
    // vers le puzzle (phase='puzzle', timeLeft=60) recrée l'interval ici.
    // Sans 'phase' dans les deps, le puzzle restait figé à 60s.
    useEffect(() => {
        if (!sessionId || result) return;
        const t = setInterval(() => {
            setTimeLeft((s) => {
                if (s <= 1) {
                    clearInterval(t);
                    return 0;
                }
                return s - 1;
            });
        }, 1000);
        return () => clearInterval(t);
    }, [sessionId, result, phase]);

    // Transition vers le puzzle : pièces mélangées dans la réserve,
    // grille vide — le joueur reconstitue l'image morceau par morceau.
    const startPuzzle = () => {
        const order = Array.from({ length: PUZZLE_SIZE * PUZZLE_SIZE }, (_, i) => i);
        for (let i = order.length - 1; i > 0; i--) {
            const j = Math.floor(Math.random() * (i + 1));
            [order[i], order[j]] = [order[j], order[i]];
        }
        setPuzzleGrid(Array(PUZZLE_SIZE * PUZZLE_SIZE).fill(null));
        setPuzzleTray(order);
        setSelectedPiece(null);
        // Image différente à chaque partie (re-tirage si identique à la précédente)
        let img = PUZZLE_IMAGES[Math.floor(Math.random() * PUZZLE_IMAGES.length)];
        if (PUZZLE_IMAGES.length > 1) {
            while (img === lastPuzzleImageRef.current) {
                img = PUZZLE_IMAGES[Math.floor(Math.random() * PUZZLE_IMAGES.length)];
            }
        }
        lastPuzzleImageRef.current = img;
        setPuzzleImage(img);
        puzzleSolvedRef.current = 0;
        setModelVisible(true);
        setPreviewLeft(5);
        setPhase('puzzle');
        setTimeLeft(60); // 60s pour le puzzle
    };

    // Fin de phase Objets Cachés : transition vers le puzzle (obligatoire)
    useEffect(() => {
        if (!sessionId || result || submitting || loading) return;
        const allFound = objects.length > 0 && foundIds.size >= objects.length;
        if (phase === 'hidden' && (allFound || timeLeft === 0)) {
            startPuzzle();
        } else if (phase === 'puzzle' && timeLeft === 0) {
            submitResult();
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [timeLeft, foundIds, objects.length, sessionId, result, phase]);

    const submitResult = async () => {
        if (!sessionId || submitting || result) return;
        setSubmitting(true);
        try {
            const elapsed = Math.max(1, Math.round((Date.now() - sessionStartRef.current) / 1000));
            const res = await apiFetch<AttemptResult>('/solo/hiddenobjects/submit', {
                method: 'POST',
                body: JSON.stringify({
                    sessionId,
                    timeSeconds: elapsed,
                    puzzleSolved: puzzleSolvedRef.current,
                }),
            });
            setResult(res ?? {});
            await refreshUser();
            if (res?.passed) {
                toast.success('Laboratoire réussi — défi gagné !');
            } else {
                toast.error('Défi échoué — réessaie !');
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur de finalisation.');
        } finally {
            setSubmitting(false);
        }
    };

    // Pendant les 5 s d'aperçu, le puzzle est verrouillé : le joueur doit
    // mémoriser le modèle. Toute interaction affiche une alerte explicative.
    const previewAlertAt = useRef(0);
    const warnPreviewLocked = () => {
        const now = Date.now();
        if (now - previewAlertAt.current > 2000) {
            previewAlertAt.current = now;
            toast.warning('👀 Mémorise d\'abord le modèle — le puzzle se joue quand il disparaît !');
        }
    };

    // Clic sur une pièce de la réserve : la sélectionne (ou la désélectionne)
    const handleTrayClick = (piece: number) => {
        if (phase !== 'puzzle' || result) return;
        if (modelVisible) {
            warnPreviewLocked();
            return;
        }
        setSelectedPiece((prev) => (prev === piece ? null : piece));
    };

    // Clic sur une case de la grille : pose la pièce sélectionnée,
    // échange avec une pièce posée, ou reprend une pièce posée.
    const handleCellClick = (cell: number) => {
        if (phase !== 'puzzle' || result) return;
        if (modelVisible) {
            warnPreviewLocked();
            return;
        }
        const occupant = puzzleGrid[cell];

        if (selectedPiece !== null) {
            const grid = [...puzzleGrid];
            const tray = [...puzzleTray];
            if (occupant !== null) tray.push(occupant); // l'ancienne pièce retourne en réserve
            grid[cell] = selectedPiece;
            setPuzzleGrid(grid);
            setPuzzleTray(tray.filter((p) => p !== selectedPiece));
            setSelectedPiece(null);
        } else if (occupant !== null) {
            // Reprendre la pièce posée dans la réserve
            const grid = [...puzzleGrid];
            grid[cell] = null;
            setPuzzleGrid(grid);
            setPuzzleTray((prev) => [...prev, occupant]);
        }

        // Victoire : toutes les pièces posées à la bonne place
        const next = [...puzzleGrid];
        if (selectedPiece !== null) {
            next[cell] = selectedPiece;
        } else if (occupant !== null) {
            next[cell] = null;
        }
        const solved = next.every((p, i) => p === i);
        puzzleSolvedRef.current = next.filter((p, i) => p === i).length;
        if (solved) {
            setPhase('done');
            submitResult();
        }
    };

    // Valider : retire les pièces mal placées (retourne à la réserve),
    // garde les pièces bien placées — avec feedback pour le joueur.
    const validatePuzzle = () => {
        if (phase !== 'puzzle' || result || modelVisible) return;
        const grid = [...puzzleGrid];
        const tray = [...puzzleTray];
        let retirees = 0;
        grid.forEach((piece, cell) => {
            if (piece !== null && piece !== cell) {
                // Pièce mal placée : retour en réserve
                tray.push(piece);
                grid[cell] = null;
                retirees++;
            }
        });
        setPuzzleGrid(grid);
        setPuzzleTray(tray);
        setSelectedPiece(null);
        // Met à jour le compteur de pièces correctes
        puzzleSolvedRef.current = grid.filter((p, i) => p === i).length;
        if (retirees > 0) {
            toast.info(`${retirees} pièce(s) mal placée(s) retournée(s) en réserve.`);
        } else {
            toast.success('Tout est bien placé — continue !');
        }
    };

    const handleObjectClick = async (obj: CacheObject) => {
        if (!sessionId || result || submitting || foundIds.has(obj.id)) return;
        try {
            const res = await apiFetch<{ found?: boolean }>('/solo/hiddenobjects/find', {
                method: 'POST',
                body: JSON.stringify({ sessionId, objectId: obj.id }),
            });
            if (res?.found) {
                setFoundIds((prev) => new Set(prev).add(obj.id));
                toast.success(`${obj.emoji} ${obj.nom} trouvé !`);
            }
        } catch {
            // clic sur un objet déjà pris ou session expirée — silencieux
        }
    };

    // Indice : fait clignoter un objet non trouvé pendant 2.5s (max 3 indices)
    const showHint = () => {
        if (phase !== 'hidden' || result || hintsLeft <= 0) return;
        const remaining = objects.filter((o) => !foundIds.has(o.id));
        if (remaining.length === 0) return;
        const pick = remaining[Math.floor(Math.random() * remaining.length)];
        setHintObj(pick);
        setHintsLeft((h) => h - 1);
        window.setTimeout(() => setHintObj(null), 2500);
    };

    const foundCount = foundIds.size;
    const totalCount = objects.length;
    // Mode « carte » : l'IA a fourni 9 cases emoji — sinon repli image statique
    const emojiPuzzle = puzzleCells !== null && puzzleCells.length === PUZZLE_SIZE * PUZZLE_SIZE;
    const progressPct = result
        ? 100
        : totalCount > 0
            ? Math.min(96, 6 + (foundCount / totalCount) * 90)
            : 8;

    if (zoneStatus === 'LOCKED') {
        return (
            <LockedZone
                title="Objets Cachés & Puzzle"
                subtitle="Ce lieu s'ouvre après avoir terminé les défis précédents de la ville."
                accentColor="#38bdf8"
                prerequisite="le Quiz de la Bibliothèque et le Memory de la Forêt"
            />
        );
    }

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(8, 12, 28, 0.72), rgba(8, 12, 28, 0.9)), url('/05_fond_laboratoire.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <style>{`@keyframes hintPulse { from { transform: translate(-50%,-50%) scale(1.25); } to { transform: translate(-50%,-50%) scale(1.45); } }`}</style>
            <div style={{ maxWidth: 1100, margin: '0 auto' }}>
                <div style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                        {phase === 'hidden' && !result && totalCount > 0 && (
                            <button
                                type="button"
                                onClick={showHint}
                                disabled={hintsLeft <= 0}
                                className="mc-btn-secondary"
                                style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: '0.85rem' }}
                                title="Révèle brièvement un objet caché"
                            >
                                💡 Indice ({hintsLeft})
                            </button>
                        )}
                        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(7,11,25,0.8)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(245,197,66,0.4)' }}>
                            <Search size={15} /> LABORATOIRE · OBJETS CACHÉS &amp; PUZZLE
                        </div>
                    </div>
                </div>

                <div
                    className="mc-card"
                    style={{
                        position: 'relative',
                        height: 175,
                        marginBottom: '1.5rem',
                        overflow: 'hidden',
                        backgroundImage: `linear-gradient(to top, rgba(7,11,25,0.86), rgba(7,11,25,0.25)), url('/05_fond_laboratoire.png')`,
                        backgroundSize: 'cover',
                        backgroundPosition: 'center',
                    }}
                >
                    <div style={{ position: 'absolute', top: 14, left: 16 }}>
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>Objets Cachés &amp; Puzzle</h1>
                        <p style={{ margin: '0.2rem 0 0', color: '#e2e8f0', fontSize: '0.9rem' }}>
                            {result
                                ? 'Partie terminée !'
                                : phase === 'puzzle'
                                    ? `🧩 Puzzle : reconstitue l'image · Temps : ${timeLeft}s`
                                    : totalCount > 0
                                        ? `Objets trouvés : ${foundCount} / ${totalCount} · Temps restant : ${timeLeft}s`
                                        : loading
                                            ? 'Chargement...'
                                            : 'Clique sur les objets cachés dans le laboratoire.'}
                        </p>
                    </div>

                    <div style={{ position: 'absolute', left: '6%', right: '6%', bottom: 22, height: 6, borderRadius: 999, background: 'rgba(255,255,255,0.22)' }}>
                        <div style={{ width: `${progressPct}%`, height: '100%', borderRadius: 999, background: 'linear-gradient(90deg, #38bdf8, #f5c542)', transition: 'width 0.4s ease' }} />
                    </div>
                </div>

                {isGuest ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Laboratoire</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            Connectez-vous pour jouer et gagner de l&apos;XP.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                ) : result ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        {result.passed ? (
                            <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        ) : (
                            <XCircle size={44} color="#f87171" style={{ margin: '0 auto 0.75rem' }} />
                        )}
                        <h2 style={{ margin: '0 0 0.5rem', color: result.passed ? '#4ade80' : '#f87171' }}>
                            {result.passed ? '🎉 Défi réussi — GAGNÉ !' : '❌ Défi échoué'}
                        </h2>
                        {!result.passed && (
                            <p style={{ color: '#94a3b8', fontSize: '0.9rem', marginTop: -6 }}>
                                Réessaie pour débloquer la suite du Laboratoire.
                            </p>
                        )}
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                            {result.detail ? <> · {result.detail}</> : null}
                            {typeof result.xpEarned === 'number' && result.xpEarned > 0 && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{result.xpEarned} XP</strong></>
                            )}
                        </p>
                        <GameRating gameType="ENIGME" />
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={startGame}>Rejouer</button>
                            {/* Niveau suivant : Arène (uniquement si réussi) */}
                            {result.passed && (
                                <Link to="/solo/arena" className="mc-btn" style={{ background: 'linear-gradient(135deg, #22c55e, #16a34a)' }}>
                                    Niveau suivant : Arène
                                </Link>
                            )}
                            <Link to="/city" className="mc-btn-secondary">Retour à la ville</Link>
                        </div>
                    </div>
                ) : phase === 'puzzle' ? (
                    <div className="mc-card" style={{ padding: '1.5rem', background: 'rgba(9,14,30,0.92)' }}>
                        <h2 style={{ margin: '0 0 0.4rem', color: '#f5c542', textAlign: 'center' }}>
                            {emojiPuzzle ? `🧩 Puzzle — Reconstitue la carte${puzzleTheme ? ` « ${puzzleTheme} »` : ''}` : '🧩 Puzzle — Reconstitue l\u2019image'}
                        </h2>
                        <p style={{ color: '#cbd5e1', textAlign: 'center', marginBottom: '0.6rem' }}>
                            {modelVisible
                                ? `👀 Mémorise le modèle — il disparaît dans ${previewLeft}s !`
                                : 'Le modèle est caché : organise le puzzle de mémoire. Clique une pièce en réserve puis une case. ⏱️ ' + timeLeft + 's'}
                        </p>
                        {!modelVisible && (
                            <div style={{ textAlign: 'center', marginBottom: '1rem' }}>
                                <button
                                    type="button"
                                    onClick={validatePuzzle}
                                    className="mc-btn-secondary"
                                    style={{ fontSize: '0.8rem', padding: '0.4rem 0.8rem' }}
                                    title="Retire les pièces mal placées et les remet dans la réserve"
                                >
                                    Valider
                                </button>
                                <p style={{ margin: '0.4rem 0 0', fontSize: '0.72rem', color: '#94a3b8' }}>
                                    Vérifie tes pièces : celles mal placées retournent en réserve, les bonnes restent.
                                </p>
                            </div>
                        )}
                        <div style={{ display: 'flex', gap: '1.25rem', alignItems: 'flex-start', justifyContent: 'center', flexWrap: 'wrap' }}>
                            {/* Carte modèle : visible 5 s puis masquée — le joueur joue de mémoire */}
                            <div className="mc-card" style={{ padding: '0.75rem', textAlign: 'center', background: 'rgba(15,23,42,0.6)', flexShrink: 0 }}>
                                <div style={{ fontSize: '0.8rem', color: '#94a3b8', fontWeight: 600, marginBottom: 6 }}>
                                    {modelVisible ? `MODÈLE (${previewLeft}s)` : 'MODÈLE MASQUÉ'}
                                </div>
                                {modelVisible ? (
                                    emojiPuzzle ? (
                                        // Carte IA : grille 3×3 d'émojis à thème
                                        <div style={{
                                            display: 'grid',
                                            gridTemplateColumns: `repeat(${PUZZLE_SIZE}, 44px)`,
                                            gap: 4,
                                            padding: 8,
                                            borderRadius: 10,
                                            border: '2px solid rgba(245,197,66,0.5)',
                                            background: 'linear-gradient(135deg, rgba(245,197,66,0.14), rgba(56,189,248,0.1))',
                                            boxShadow: '0 0 18px rgba(245,197,66,0.25)',
                                        }}>
                                            {puzzleCells.map((c, i) => (
                                                <div
                                                    key={i}
                                                    title={c.nom}
                                                    style={{
                                                        width: 44, height: 44,
                                                        display: 'flex', alignItems: 'center', justifyContent: 'center',
                                                        fontSize: '1.55rem',
                                                        background: 'rgba(15,23,42,0.65)',
                                                        border: '1px solid rgba(148,163,184,0.25)',
                                                        borderRadius: 6,
                                                    }}
                                                >
                                                    {c.emoji}
                                                </div>
                                            ))}
                                        </div>
                                    ) : (
                                        <img
                                            src={puzzleImage}
                                            alt="Image à reconstituer"
                                            style={{
                                                width: 190,
                                                maxWidth: '60vw',
                                                aspectRatio: '1',
                                                objectFit: 'cover',
                                                borderRadius: 10,
                                                border: '2px solid rgba(245,197,66,0.5)',
                                                boxShadow: '0 0 18px rgba(245,197,66,0.25)',
                                                display: 'block',
                                            }}
                                        />
                                    )
                                ) : (
                                    <div style={{
                                        width: 190,
                                        maxWidth: '60vw',
                                        aspectRatio: '1',
                                        borderRadius: 10,
                                        border: '2px dashed rgba(148,163,184,0.4)',
                                        background: 'rgba(15,23,42,0.4)',
                                        display: 'flex',
                                        flexDirection: 'column',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        gap: 8,
                                        color: '#64748b',
                                        fontSize: '0.85rem',
                                        fontWeight: 600,
                                    }}>
                                        <Eye size={26} />
                                        <span>{emojiPuzzle ? 'Mémorise la carte !' : 'Mémorise l\u2019image !'}</span>
                                    </div>
                                )}
                            </div>
                            {/* Grille vide : le joueur reconstitue l'image —
                                estompée pendant l'aperçu du modèle */}
                            <div
                                style={{
                                    display: 'grid',
                                    gridTemplateColumns: `repeat(${PUZZLE_SIZE}, 1fr)`,
                                    gap: '0.3rem',
                                    width: 300,
                                    maxWidth: '70vw',
                                    opacity: modelVisible ? 0.4 : 1,
                                    filter: modelVisible ? 'grayscale(0.7)' : 'none',
                                    transition: 'opacity 0.4s, filter 0.4s',
                                }}
                            >
                                {puzzleGrid.map((piece, cell) => (
                                    <button
                                        key={cell}
                                        type="button"
                                        onClick={() => handleCellClick(cell)}
                                        style={{
                                            aspectRatio: '1',
                                            padding: 0,
                                            border: piece === null
                                                ? '2px dashed #475569'
                                                : '2px solid #38bdf8',
                                            borderRadius: 6,
                                            backgroundColor: 'rgba(15,23,42,0.4)',
                                            ...(piece !== null && !emojiPuzzle && {
                                                backgroundImage: `url('${puzzleImage}')`,
                                                backgroundSize: '300% 300%',
                                                ...pieceBg(piece),
                                            }),
                                            cursor: 'pointer',
                                            transition: 'transform 0.15s, border-color 0.15s',
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'center',
                                        }}
                                        title={piece === null ? `Case ${cell + 1}` : 'Cliquer pour reprendre la pièce'}
                                    >
                                        {piece !== null && emojiPuzzle && puzzleCells && (
                                            <span style={{ fontSize: '1.7rem' }}>{puzzleCells[piece].emoji}</span>
                                        )}
                                    </button>
                                ))}
                            </div>
                            {/* Réserve : pièces mélangées — estompée pendant l'aperçu */}
                            <div style={{
                                display: 'flex',
                                flexDirection: 'column',
                                gap: '0.6rem',
                                alignItems: 'center',
                                opacity: modelVisible ? 0.4 : 1,
                                filter: modelVisible ? 'grayscale(0.7)' : 'none',
                                transition: 'opacity 0.4s, filter 0.4s',
                            }}>
                                <div style={{ fontSize: '0.8rem', color: '#94a3b8', fontWeight: 600 }}>PIÈCES</div>
                                <div style={{
                                    display: 'grid',
                                    gridTemplateColumns: 'repeat(3, 52px)',
                                    gap: '0.35rem',
                                }}>
                                    {puzzleTray.map((piece) => (
                                        <button
                                            key={piece}
                                            type="button"
                                            onClick={() => handleTrayClick(piece)}
                                            style={{
                                                width: 52,
                                                aspectRatio: '1',
                                                padding: 0,
                                                border: selectedPiece === piece
                                                    ? '3px solid #f5c542'
                                                    : '2px solid #475569',
                                                borderRadius: 6,
                                                backgroundColor: 'rgba(15,23,42,0.4)',
                                                ...(!emojiPuzzle && {
                                                    backgroundImage: `url('${puzzleImage}')`,
                                                    backgroundSize: '300% 300%',
                                                    ...pieceBg(piece),
                                                }),
                                                cursor: 'pointer',
                                                transform: selectedPiece === piece ? 'scale(1.12)' : 'none',
                                                boxShadow: selectedPiece === piece ? '0 0 10px rgba(245,197,66,0.6)' : 'none',
                                                transition: 'all 0.15s',
                                                display: 'flex',
                                                alignItems: 'center',
                                                justifyContent: 'center',
                                            }}
                                            title={emojiPuzzle && puzzleCells ? puzzleCells[piece].nom : 'Cliquer pour sélectionner'}
                                        >
                                            {emojiPuzzle && puzzleCells && (
                                                <span style={{ fontSize: '1.5rem' }}>{puzzleCells[piece].emoji}</span>
                                            )}
                                        </button>
                                    ))}
                                </div>
                            </div>
                        </div>
                    </div>
                ) : totalCount === 0 && loading ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        Chargement de la scène...
                    </div>
                ) : totalCount === 0 ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        <Search size={40} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        <p style={{ color: '#cbd5e1' }}>Aucune partie à afficher.</p>
                        <button type="button" className="mc-btn" onClick={startGame}>Réessayer</button>
                    </div>
                ) : (
                    <>
                        {/* Scène de jeu : objets cachés en surimpression */}
                        <div
                            className="mc-card"
                            style={{
                                position: 'relative',
                                width: '100%',
                                aspectRatio: '16 / 8',
                                overflow: 'hidden',
                                backgroundImage: `linear-gradient(rgba(7,11,25,0.15), rgba(7,11,25,0.45)), url('${SCENE_IMAGE}')`,
                                backgroundSize: 'cover',
                                backgroundPosition: 'center',
                                marginBottom: '1rem',
                            }}
                        >
                            {objects.map((obj, idx) => {
                                const found = foundIds.has(obj.id);
                                const hinted = hintObj?.id === obj.id && !found;
                                // Camouflage : rotation + échelle pseudo-aléatoires par objet
                                const rot = ((idx * 47) % 40) - 20;      // -20° → +19°
                                const scale = 0.7 + ((idx * 29) % 45) / 100; // 0.70 → 1.14
                                return (
                                    <button
                                        key={obj.id}
                                        type="button"
                                        onClick={() => handleObjectClick(obj)}
                                        title={found ? `${obj.nom} — trouvé !` : hinted ? `Indice : ${obj.nom} !` : 'Objet caché'}
                                        style={{
                                            position: 'absolute',
                                            left: `${obj.x}%`,
                                            top: `${obj.y}%`,
                                            transform: `translate(-50%, -50%) rotate(${found || hinted ? 0 : rot}deg) scale(${found || hinted ? 1.25 : scale})`,
                                            width: 46,
                                            height: 46,
                                            border: hinted ? '3px solid #f5c542' : 'none',
                                            borderRadius: hinted ? '50%' : 0,
                                            background: hinted ? 'rgba(245,197,66,0.35)' : 'transparent',
                                            fontSize: hinted ? '1.9rem' : '1.45rem',
                                            cursor: found ? 'default' : 'pointer',
                                            opacity: found || hinted ? 1 : 0.32,
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'center',
                                            transition: 'all 0.25s ease',
                                            filter: found || hinted ? 'none' : 'saturate(0.5) brightness(0.9)',
                                            textShadow: hinted ? '0 0 12px #f5c542, 0 1px 3px rgba(0,0,0,0.6)' : '0 1px 3px rgba(0,0,0,0.6)',
                                            animation: hinted ? 'hintPulse 0.6s ease-in-out infinite alternate' : 'none',
                                        }}
                                    >
                                        <span style={{ position: 'relative' }}>
                                            {obj.emoji}
                                            {found && (
                                                <CheckCircle2
                                                    size={16}
                                                    color="#4ade80"
                                                    style={{ position: 'absolute', top: -8, right: -10, background: '#0b1120', borderRadius: '50%' }}
                                                />
                                            )}
                                        </span>
                                    </button>
                                );
                            })}
                            {submitting && (
                                <div style={{ position: 'absolute', inset: 0, display: 'flex', alignItems: 'center', justifyContent: 'center', background: 'rgba(7,11,25,0.6)', color: '#f5c542', fontWeight: 700 }}>
                                    Calcul du score...
                                </div>
                            )}
                        </div>

                        {/* Liste des objets à trouver */}
                        <div className="mc-card" style={{ padding: '1.1rem 1.35rem', background: 'rgba(9,14,30,0.92)' }}>
                            <h3 style={{ margin: '0 0 0.75rem', fontSize: '1rem', color: '#f5c542' }}>Objets à trouver</h3>
                            <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.6rem' }}>
                                {objects.map((obj) => {
                                    const found = foundIds.has(obj.id);
                                    return (
                                        <span
                                            key={obj.id}
                                            style={{
                                                display: 'inline-flex',
                                                alignItems: 'center',
                                                gap: 6,
                                                padding: '0.35rem 0.8rem',
                                                borderRadius: 999,
                                                fontSize: '0.85rem',
                                                fontWeight: 600,
                                                background: found ? 'rgba(34,197,94,0.18)' : 'rgba(148,163,184,0.12)',
                                                border: `1px solid ${found ? 'rgba(74,222,128,0.6)' : 'rgba(148,163,184,0.3)'}`,
                                                color: found ? '#86efac' : '#cbd5e1',
                                                textDecoration: found ? 'line-through' : 'none',
                                            }}
                                        >
                                            {found ? <CheckCircle2 size={14} /> : <XCircle size={14} color="#64748b" />}
                                            {obj.emoji} {obj.nom}
                                        </span>
                                    );
                                })}
                            </div>
                        </div>
                    </>
                )}
            </div>
        </div>
    );
}
