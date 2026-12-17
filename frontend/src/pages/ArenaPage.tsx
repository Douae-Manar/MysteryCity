import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, CheckCircle2, Flame, Timer, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface ArenaQuestion {
    id: number | string;
    question?: string;
    prompt?: string;
    options?: string[];
    choices?: string[];
}

interface ArenaStartResponse {
    attemptId?: number | string;
    sessionId?: number | string;
    durationSeconds?: number;
    questions?: ArenaQuestion[];
}

interface ArenaSubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
}

export function ArenaPage() {
    const { refreshUser } = useAuth();
    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [questions, setQuestions] = useState<ArenaQuestion[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [secondsLeft, setSecondsLeft] = useState<number>(60);
    const [running, setRunning] = useState(false);
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<ArenaSubmitResponse | null>(null);

    const startArena = async () => {
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);
        setRunning(false);

        try {
            const data = await apiFetch<ArenaStartResponse>('/arena/start', {
                method: 'POST',
                body: JSON.stringify({}),
            });
            const qs = Array.isArray(data?.questions) ? data.questions : [];
            if (qs.length === 0) {
                toast.info('Aucune question reçue pour l’Arène.');
                setQuestions([]);
            } else {
                setSessionId(data?.attemptId ?? data?.sessionId ?? null);
                setQuestions(qs);
                setSecondsLeft(typeof data?.durationSeconds === 'number' && data.durationSeconds > 0 ? data.durationSeconds : 60);
                setRunning(true);
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de démarrer l’Arène.');
        } finally {
            setLoading(false);
        }
    };

    const handleSubmitArena = async () => {
        if (submitting) return;
        setRunning(false);
        setSubmitting(true);

        try {
            const res = await apiFetch<ArenaSubmitResponse>('/arena/submit', {
                method: 'POST',
                body: JSON.stringify({
                    sessionId,
                    attemptId: sessionId,
                    answers,
                    remainingSeconds: secondsLeft,
                }),
            });
            setResult(res ?? {});
            await refreshUser();
            toast.success('Défi de l’Arène terminé !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur lors de la soumission de l’Arène.');
        } finally {
            setSubmitting(false);
        }
    };

    useEffect(() => {
        if (!running) return;
        if (secondsLeft <= 0) {
            handleSubmitArena();
            return;
        }
        const id = window.setInterval(() => {
            setSecondsLeft((prev) => Math.max(0, prev - 1));
        }, 1000);
        return () => clearInterval(id);
    }, [running, secondsLeft]);

    const currentQuestion = questions[currentIndex];
    const questionKey = currentQuestion ? String(currentQuestion.id ?? currentIndex) : '';
    const choices = currentQuestion?.options || currentQuestion?.choices || [];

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
                    minHeight: 160,
                    display: 'flex',
                    alignItems: 'flex-end',
                }}
            >
                <img
                    src="/images/07_fond_arene.png"
                    alt="Arène chronométrée"
                    style={{
                        position: 'absolute',
                        inset: 0,
                        width: '100%',
                        height: '100%',
                        objectFit: 'cover',
                        opacity: 0.42,
                    }}
                />
                <div style={{ position: 'relative', padding: '1.5rem', width: '100%', background: 'linear-gradient(transparent, rgba(7,11,25,0.92))' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                        <Flame size={16} /> ARÈNE · NIVEAU 1
                    </div>
                    <h1 style={{ margin: '0.3rem 0 0', fontSize: '1.8rem' }}>Quiz Chronométré</h1>
                </div>
            </div>

            {!result && questions.length === 0 && (
                <div className="mc-card" style={{ padding: '1.75rem' }}>
                    <h3 style={{ marginTop: 0 }}>Prêt pour l&apos;épreuve de vitesse ?</h3>
                    <p style={{ color: '#94a3b8', marginBottom: '1.25rem' }}>
                        Répondez au maximum de questions avant la fin du compte à rebours.
                    </p>
                    <button type="button" className="mc-btn" disabled={loading} onClick={startArena}>
                        {loading ? 'Chargement de l’Arène...' : 'Démarrer le chrono'}
                    </button>
                </div>
            )}

            {!result && questions.length > 0 && currentQuestion && (
                <div className="mc-card" style={{ padding: '1.75rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', gap: '1rem' }}>
            <span style={{ color: '#94a3b8', fontSize: '0.9rem' }}>
              Question {currentIndex + 1} / {questions.length}
            </span>
                        <span
                            style={{
                                display: 'inline-flex',
                                alignItems: 'center',
                                gap: 6,
                                padding: '0.35rem 0.75rem',
                                borderRadius: 999,
                                fontWeight: 700,
                                background: secondsLeft <= 10 ? 'rgba(239, 68, 68, 0.2)' : 'rgba(245, 197, 66, 0.15)',
                                color: secondsLeft <= 10 ? '#fca5a5' : '#f5c542',
                            }}
                        >
              <Timer size={15} /> {secondsLeft}s
            </span>
                    </div>

                    <h2 style={{ margin: '0 0 1.25rem', fontSize: '1.25rem', lineHeight: 1.45 }}>
                        {currentQuestion.question || currentQuestion.prompt}
                    </h2>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem', marginBottom: '1.5rem' }}>
                        {choices.map((choice, idx) => {
                            const isSelected = answers[questionKey] === choice;
                            return (
                                <button
                                    key={idx}
                                    type="button"
                                    onClick={() => setAnswers((prev) => ({ ...prev, [questionKey]: choice }))}
                                    className={isSelected ? 'mc-btn' : 'mc-btn-secondary'}
                                    style={{
                                        textAlign: 'left',
                                        display: 'flex',
                                        alignItems: 'center',
                                        justifyContent: 'space-between',
                                    }}
                                >
                                    <span>{choice}</span>
                                    {isSelected && <CheckCircle2 size={17} />}
                                </button>
                            );
                        })}
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.75rem' }}>
                        <button
                            type="button"
                            className="mc-btn-secondary"
                            disabled={currentIndex === 0}
                            onClick={() => setCurrentIndex((i) => Math.max(0, i - 1))}
                        >
                            Précédent
                        </button>

                        {currentIndex < questions.length - 1 ? (
                            <button
                                type="button"
                                className="mc-btn"
                                onClick={() => setCurrentIndex((i) => Math.min(questions.length - 1, i + 1))}
                            >
                                Suivant
                            </button>
                        ) : (
                            <button
                                type="button"
                                className="mc-btn"
                                disabled={submitting}
                                onClick={handleSubmitArena}
                            >
                                {submitting ? 'Validation...' : 'Terminer l’Arène'}
                            </button>
                        )}
                    </div>
                </div>
            )}

            {result && (
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                    <Trophy size={42} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                    <h2 style={{ margin: '0 0 0.5rem' }}>Résultat de l&apos;Arène</h2>
                    <p style={{ color: '#cbd5e1', fontSize: '1.05rem' }}>
                        Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                        {typeof result.xpEarned === 'number' && (
                            <> · XP gagné : <strong style={{ color: '#22c55e' }}>+{result.xpEarned} XP</strong></>
                        )}
                    </p>

                    <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.5rem', flexWrap: 'wrap' }}>
                        <button type="button" className="mc-btn" onClick={startArena}>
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