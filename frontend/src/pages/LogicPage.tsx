import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, FlaskConical, Lightbulb, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface LogicPuzzle {
    id: number | string;
    title?: string;
    question?: string;
    prompt?: string;
    hint?: string;
    options?: string[];
}

interface LogicSubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
}

const FALLBACK_PUZZLES: LogicPuzzle[] = [
    {
        id: 'logic-1',
        title: 'Suite Mystérieuse',
        question: 'Quel nombre vient ensuite dans la suite : 2, 6, 12, 20, 30, ?',
        hint: 'Observez l’écart entre deux nombres consécutifs (+4, +6, +8, +10...).',
    },
    {
        id: 'logic-2',
        title: 'Les Trois Coffres',
        question:
            'Un seul coffre contient la clé : le coffre d’or dit "La clé est ici", le coffre d’argent dit "La clé n’est pas dans le coffre d’or", le coffre de bronze dit "La clé n’est pas ici". Si une seule affirmation est vraie, quel coffre contient la clé ?',
        hint: 'Comparez les affirmations du coffre d’or et du coffre d’argent.',
    },
];

export function LogicPage() {
    const { refreshUser } = useAuth();
    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [puzzles, setPuzzles] = useState<LogicPuzzle[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [showHint, setShowHint] = useState(false);
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<LogicSubmitResponse | null>(null);

    const startLogic = async () => {
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);
        setShowHint(false);

        try {
            const data = await apiFetch<any>('/logic/start', {
                method: 'POST',
                body: JSON.stringify({}),
            });
            const items = Array.isArray(data?.puzzles)
                ? data.puzzles
                : Array.isArray(data?.questions)
                    ? data.questions
                    : [];
            setSessionId(data?.attemptId ?? data?.sessionId ?? null);
            setPuzzles(items.length > 0 ? items : FALLBACK_PUZZLES);
        } catch (err) {
            if (err instanceof ApiError && err.status >= 500) {
                toast.info('Énigmes locales chargées en attendant la réponse serveur.');
            }
            setPuzzles(FALLBACK_PUZZLES);
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        startLogic();
    }, []);

    const currentPuzzle = puzzles[currentIndex];
    const puzzleKey = currentPuzzle ? String(currentPuzzle.id ?? currentIndex) : '';
    const currentAnswer = answers[puzzleKey] ?? '';

    const handleSubmitLogic = async () => {
        setSubmitting(true);
        try {
            const res = await apiFetch<LogicSubmitResponse>('/logic/submit', {
                method: 'POST',
                body: JSON.stringify({
                    sessionId,
                    attemptId: sessionId,
                    answers,
                }),
            });
            setResult(res ?? { score: 100, passed: true });
            await refreshUser();
            toast.success('Énigmes soumises !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur lors de la soumission des énigmes.');
        } finally {
            setSubmitting(false);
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
                    src="/images/05_fond_laboratoire.png"
                    alt="Laboratoire des Énigmes"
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
                    }}
                >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                        <FlaskConical size={16} /> LABORATOIRE · NIVEAU 1
                    </div>
                    <h1 style={{ margin: '0.25rem 0 0', fontSize: '1.75rem' }}>Énigmes Logiques</h1>
                </div>
            </div>

            {loading ? (
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', color: '#94a3b8' }}>
                    Préparation des énigmes...
                </div>
            ) : !result && currentPuzzle ? (
                <div className="mc-card" style={{ padding: '1.75rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                        <span>{currentPuzzle.title || `Énigme #${currentIndex + 1}`}</span>
                        <span>Énigme {currentIndex + 1} / {puzzles.length}</span>
                    </div>

                    <p style={{ margin: '0 0 1.25rem', fontSize: '1.15rem', lineHeight: 1.55 }}>
                        {currentPuzzle.question || currentPuzzle.prompt}
                    </p>

                    {Array.isArray(currentPuzzle.options) && currentPuzzle.options.length > 0 ? (
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.65rem', marginBottom: '1.25rem' }}>
                            {currentPuzzle.options.map((opt, idx) => (
                                <button
                                    key={idx}
                                    type="button"
                                    onClick={() => setAnswers((prev) => ({ ...prev, [puzzleKey]: opt }))}
                                    className={currentAnswer === opt ? 'mc-btn' : 'mc-btn-secondary'}
                                    style={{ textAlign: 'left' }}
                                >
                                    {opt}
                                </button>
                            ))}
                        </div>
                    ) : (
                        <div style={{ marginBottom: '1.25rem' }}>
                            <input
                                className="mc-input"
                                type="text"
                                value={currentAnswer}
                                onChange={(e) => setAnswers((prev) => ({ ...prev, [puzzleKey]: e.target.value }))}
                                placeholder="Écrivez votre réponse ici..."
                            />
                        </div>
                    )}

                    {currentPuzzle.hint && (
                        <div style={{ marginBottom: '1.25rem' }}>
                            <button
                                type="button"
                                onClick={() => setShowHint((h) => !h)}
                                className="mc-btn-secondary"
                                style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontSize: '0.86rem' }}
                            >
                                <Lightbulb size={15} color="#f5c542" /> {showHint ? 'Masquer l’indice' : 'Afficher un indice'}
                            </button>
                            {showHint && (
                                <p style={{ marginTop: '0.65rem', color: '#fde68a', fontSize: '0.92rem' }}>
                                    {currentPuzzle.hint}
                                </p>
                            )}
                        </div>
                    )}

                    <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.75rem' }}>
                        <button
                            type="button"
                            className="mc-btn-secondary"
                            disabled={currentIndex === 0}
                            onClick={() => {
                                setShowHint(false);
                                setCurrentIndex((i) => Math.max(0, i - 1));
                            }}
                        >
                            Précédent
                        </button>

                        {currentIndex < puzzles.length - 1 ? (
                            <button
                                type="button"
                                className="mc-btn"
                                onClick={() => {
                                    setShowHint(false);
                                    setCurrentIndex((i) => Math.min(puzzles.length - 1, i + 1));
                                }}
                            >
                                Suivant
                            </button>
                        ) : (
                            <button
                                type="button"
                                className="mc-btn"
                                disabled={submitting}
                                onClick={handleSubmitLogic}
                            >
                                {submitting ? 'Validation...' : 'Valider les énigmes'}
                            </button>
                        )}
                    </div>
                </div>
            ) : result ? (
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                    <Trophy size={42} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                    <h2 style={{ margin: '0 0 0.5rem' }}>Résultat des Énigmes</h2>
                    <p style={{ color: '#cbd5e1', fontSize: '1.05rem' }}>
                        Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                        {typeof result.xpEarned === 'number' && (
                            <> · XP gagné : <strong style={{ color: '#22c55e' }}>+{result.xpEarned} XP</strong></>
                        )}
                    </p>

                    <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.5rem', flexWrap: 'wrap' }}>
                        <button type="button" className="mc-btn" onClick={startLogic}>
                            Rejouer
                        </button>
                        <Link to="/city" className="mc-btn-secondary">
                            Retourner à la ville
                        </Link>
                    </div>
                </div>
            ) : null}
        </div>
    );
}