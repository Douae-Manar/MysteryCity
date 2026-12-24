import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, CheckCircle2, Eye, Flame, Lock, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface ArenaQuestion {
    id: number | string;
    question?: string;
    questionText?: string;
    prompt?: string;
    options?: string[] | Record<string, string>;
    choices?: string[] | Record<string, string>;
}

interface ArenaStartResponse {
    attemptId?: number | string;
    sessionId?: number | string;
    timeLimit?: number;
    questions?: ArenaQuestion[];
}

interface ArenaSubmitResponse {
    score?: number;
    xpEarned?: number;
}

interface ChoiceItem {
    key: string;
    label: string;
    value: string;
}

const AVATAR_MAP: Record<string, { label: string; src: string }> = {
    avatar_01: { label: 'Aventurier', src: '/avatar_01.png' },
    avatar_02: { label: 'Explorateur', src: '/avatar_02.png' },
    avatar_03: { label: 'Érudite', src: '/avatar_03.png' },
    avatar_04: { label: 'Détective', src: '/avatar_04.png' },
    avatar_05: { label: 'Scientifique', src: '/avatar_05.png' },
    avatar_06: { label: 'Stratège', src: '/avatar_06.png' },
};

function normalizeChoices(raw?: string[] | Record<string, string>): ChoiceItem[] {
    if (!raw) return [];
    if (Array.isArray(raw)) {
        return raw.map((label, idx) => ({
            key: String(idx),
            label: String(label),
            value: String(label),
        }));
    }
    if (typeof raw === 'object') {
        return Object.entries(raw).map(([key, label]) => ({
            key,
            label: String(label),
            value: key,
        }));
    }
    return [];
}

export function ArenaPage() {
    const { isGuest, refreshUser } = useAuth();
    const navigate = useNavigate();

    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [questions, setQuestions] = useState<ArenaQuestion[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [secondsLeft, setSecondsLeft] = useState(90);
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<ArenaSubmitResponse | null>(null);

    const startedOnceRef = useRef(false);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    const startArena = useCallback(async () => {
        if (isGuest) return;
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);
        setSecondsLeft(90);
        try {
            const data = await apiFetch<ArenaStartResponse>('/solo/arena/start', { method: 'POST' });
            const qs = Array.isArray(data?.questions) ? data.questions : [];
            setSessionId(data?.attemptId ?? data?.sessionId ?? null);
            if (typeof data?.timeLimit === 'number' && data.timeLimit > 0) {
                setSecondsLeft(data.timeLimit);
            }
            setQuestions(qs);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement Arène impossible.');
        } finally {
            setLoading(false);
        }
    }, [isGuest]);

    useEffect(() => {
        if (isGuest) return;
        if (startedOnceRef.current) return;
        startedOnceRef.current = true;
        startArena();
    }, [isGuest, startArena]);

    const handleSubmit = useCallback(async () => {
        if (!sessionId || submitting) return;
        setSubmitting(true);
        try {
            const res = await apiFetch<ArenaSubmitResponse>('/solo/arena/submit', {
                method: 'POST',
                body: JSON.stringify({ attemptId: sessionId, answers }),
            });
            setResult(res ?? {});
            await refreshUser();
            toast.success('Arène terminée !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur soumission Arène.');
        } finally {
            setSubmitting(false);
        }
    }, [sessionId, submitting, answers, refreshUser]);

    useEffect(() => {
        if (isGuest || result || questions.length === 0) return;
        const t = window.setInterval(() => {
            setSecondsLeft((s) => {
                if (s <= 1) {
                    window.clearInterval(t);
                    handleSubmit();
                    return 0;
                }
                return s - 1;
            });
        }, 1000);
        return () => window.clearInterval(t);
    }, [isGuest, result, questions.length, handleSubmit]);

    const currentQuestion = questions[currentIndex];
    const questionKey = currentQuestion ? String(currentQuestion.id ?? currentIndex) : '';
    const choices = normalizeChoices(currentQuestion?.options ?? currentQuestion?.choices);
    const isObjectOptions =
        Boolean(currentQuestion?.options && !Array.isArray(currentQuestion.options)) ||
        Boolean(currentQuestion?.choices && !Array.isArray(currentQuestion.choices));

    const handleSelect = (value: string) => {
        if (!questionKey) return;
        setAnswers((prev) => ({ ...prev, [questionKey]: value }));
    };

    const answeredCount = Object.keys(answers).length;
    const progressPct = result
        ? 88
        : questions.length > 0
            ? Math.min(82, 8 + (answeredCount / questions.length) * 74)
            : 10;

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
                        <Flame size={15} /> ARÈNE · {secondsLeft}s
                    </div>
                </div>

                <div
                    className="mc-card"
                    style={{
                        position: 'relative',
                        height: 195,
                        marginBottom: '1.5rem',
                        overflow: 'hidden',
                        backgroundImage: `linear-gradient(to top, rgba(18,8,6,0.88), rgba(18,8,6,0.25)), url('/07_fond_arene.png')`,
                        backgroundSize: 'cover',
                        backgroundPosition: 'center',
                    }}
                >
                    <div style={{ position: 'absolute', top: 14, left: 16 }}>
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>Arène Chronométrée</h1>
                        <p style={{ margin: '0.2rem 0 0', color: '#fed7aa', fontSize: '0.9rem' }}>
                            Temps restant : {secondsLeft}s · Réponses : {answeredCount} / {questions.length || 0}
                        </p>
                    </div>

                    <div style={{ position: 'absolute', left: '6%', right: '6%', bottom: 22, height: 6, borderRadius: 999, background: 'rgba(255,255,255,0.22)' }}>
                        <div style={{ width: `${progressPct}\%`, height: '100\%', borderRadius: 999, background: 'linear-gradient(90deg, #f97316, #f5c542)', transition: 'width 0.4s ease' }} /> </div>  <div style={{ position: 'absolute', bottom: 24, left: `${progressPct}%`, transform: 'translateX(-50%)', transition: 'left 0.5s ease' }}>
                    <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 84, height: 84, objectFit: 'contain' }} />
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
                ) : result ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(15,12,22,0.92)' }}>
                        <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        <h2 style={{ margin: '0 0 0.5rem' }}>Résultat de l&apos;Arène</h2>
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                            {typeof result.xpEarned === 'number' && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{result.xpEarned} XP</strong></>
                            )}
                        </p>
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={startArena}>Rejouer</button>
                            <Link to="/city" className="mc-btn-secondary">Retour à la ville</Link>
                        </div>
                    </div>
                ) : questions.length > 0 && currentQuestion ? (
                    <div className="mc-card" style={{ padding: '1.75rem', background: 'rgba(15,12,22,0.92)' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                            <span>Arène</span>
                            <span>Question {currentIndex + 1} / {questions.length}</span>
                        </div>
                        <h2 style={{ margin: '0 0 1.25rem', fontSize: '1.25rem', lineHeight: 1.45 }}>
                            {currentQuestion.questionText || currentQuestion.question || currentQuestion.prompt}
                        </h2>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem', marginBottom: '1.5rem' }}>
                            {choices.map((choice) => {
                                const selected = answers[questionKey] === choice.value;
                                return (
                                    <button
                                        key={choice.key}
                                        type="button"
                                        onClick={() => handleSelect(choice.value)}
                                        className={selected ? 'mc-btn' : 'mc-btn-secondary'}
                                        style={{ textAlign: 'left', display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}
                                    >
                                        <span>{isObjectOptions && <strong>{choice.key}. </strong>}{choice.label}</span>
                                        {selected && <CheckCircle2 size={17} />}
                                    </button>
                                );
                            })}
                        </div>
                        <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.75rem' }}>
                            <button type="button" className="mc-btn-secondary" disabled={currentIndex === 0} onClick={() => setCurrentIndex((i) => Math.max(0, i - 1))}>
                                Précédent
                            </button>
                            {currentIndex < questions.length - 1 ? (
                                <button type="button" className="mc-btn" onClick={() => setCurrentIndex((i) => Math.min(questions.length - 1, i + 1))}>
                                    Suivant
                                </button>
                            ) : (
                                <button type="button" className="mc-btn" disabled={submitting} onClick={handleSubmit}>
                                    {submitting ? 'Validation...' : 'Terminer et soumettre'}
                                </button>
                            )}
                        </div>
                    </div>
                ) : loading ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(15,12,22,0.92)' }}>
                        Chargement de l&apos;Arène...
                    </div>
                ) : null}
            </div>
        </div>
    );
}