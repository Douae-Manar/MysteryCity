import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, CheckCircle2, Eye, Lock, Puzzle, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface LogicQuestion {
    id: number | string;
    question?: string;
    questionText?: string;
    prompt?: string;
    options?: string[] | Record<string, string>;
    choices?: string[] | Record<string, string>;
}

interface LogicStartResponse {
    attemptId?: number | string;
    sessionId?: number | string;
    questions?: LogicQuestion[];
}

interface LogicSubmitResponse {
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

const START_ENDPOINTS = [
    '/solo/enigmes/start',
    '/solo/logic/start',
    '/enigmes/start',
    '/api/solo/enigmes/start',
];

const SUBMIT_ENDPOINTS = [
    '/solo/enigmes/submit',
    '/solo/logic/submit',
    '/enigmes/submit',
    '/api/solo/enigmes/submit',
];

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

async function postFirstAvailable<T>(paths: string[], body?: string): Promise<{ data: T; path: string }> {
    let lastError: unknown;
    for (const path of paths) {
        try {
            const data = await apiFetch<T>(path, {
                method: 'POST',
                ...(body ? { body } : {}),
            });
            return { data, path };
        } catch (err) {
            lastError = err;
            if (err instanceof ApiError && err.status === 404) {
                continue;
            }
            throw err;
        }
    }
    throw lastError;
}

export function LogicPage() {
    const { isGuest, refreshUser } = useAuth();
    const navigate = useNavigate();

    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [submitPath, setSubmitPath] = useState<string>('/solo/enigmes/submit');
    const [questions, setQuestions] = useState<LogicQuestion[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<LogicSubmitResponse | null>(null);
    const startedRef = useRef(false);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    const startLogic = async () => {
        if (isGuest) return;
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);
        try {
            const { data, path } = await postFirstAvailable<LogicStartResponse>(START_ENDPOINTS);
            const qs = Array.isArray(data?.questions) ? data.questions : [];
            setSessionId(data?.attemptId ?? data?.sessionId ?? null);
            setQuestions(qs);
            setSubmitPath(path.replace(/\/start$/, '/submit'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement des énigmes impossible.');
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (isGuest || startedRef.current) return;
        startedRef.current = true;
        startLogic();
    }, [isGuest]);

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

    const handleSubmit = async () => {
        if (!sessionId) return;
        setSubmitting(true);
        try {
            const candidates = [submitPath, ...SUBMIT_ENDPOINTS.filter((p) => p !== submitPath)];
            const { data: res } = await postFirstAvailable<LogicSubmitResponse>(
                candidates,
                JSON.stringify({ attemptId: sessionId, answers }),
            );
            setResult(res ?? {});
            await refreshUser();
            toast.success('Laboratoire validé !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur soumission énigmes.');
        } finally {
            setSubmitting(false);
        }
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
                backgroundImage: `linear-gradient(rgba(8, 12, 28, 0.72), rgba(8, 12, 28, 0.9)), url('/05_fond_laboratoire.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 960, margin: '0 auto' }}>
                <div style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(7,11,25,0.8)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(245,197,66,0.4)' }}>
                        <Puzzle size={15} /> LABORATOIRE · ÉNIGMES
                    </div>
                </div>

                <div
                    className="mc-card"
                    style={{
                        position: 'relative',
                        height: 195,
                        marginBottom: '1.5rem',
                        overflow: 'hidden',
                        backgroundImage: `linear-gradient(to top, rgba(7,11,25,0.86), rgba(7,11,25,0.25)), url('/05_fond_laboratoire.png')`,
                        backgroundSize: 'cover',
                        backgroundPosition: 'center',
                    }}
                >
                    <div style={{ position: 'absolute', top: 14, left: 16 }}>
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>Laboratoire des Énigmes</h1>
                        <p style={{ margin: '0.2rem 0 0', color: '#e2e8f0', fontSize: '0.9rem' }}>
                            {result
                                ? 'Énigmes résolues !'
                                : questions.length > 0
                                    ? `Progression : ${answeredCount} / ${questions.length}`
                                    : loading
                                        ? 'Chargement...'
                                        : 'Prêt pour le défi logique.'}
                        </p>
                    </div>

                    <div style={{ position: 'absolute', left: '6%', right: '6%', bottom: 22, height: 6, borderRadius: 999, background: 'rgba(255,255,255,0.22)' }}>
                        <div style={{ width: `${progressPct}%`, height: '100%', borderRadius: 999, background: 'linear-gradient(90deg, #38bdf8, #f5c542)', transition: 'width 0.4s ease' }} />
                    </div>

                    <div style={{ position: 'absolute', bottom: 24, left: `${progressPct}%`, transform: 'translateX(-50%)', transition: 'left 0.5s ease' }}>
                        <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 84, height: 84, objectFit: 'contain' }} />
                    </div>
                </div>

                {isGuest ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Laboratoire</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            Connectez-vous pour résoudre les énigmes et gagner de l&apos;XP.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                ) : result ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        <h2 style={{ margin: '0 0 0.5rem' }}>Résultat du Laboratoire</h2>
                        <p style={{ color: '#e2e8f0', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                            {typeof result.xpEarned === 'number' && (
                                <> · XP : <strong style={{ color: '#4ade80' }}>+{result.xpEarned} XP</strong></>
                            )}
                        </p>
                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.4rem', flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn" onClick={startLogic}>Rejouer</button>
                            <Link to="/city" className="mc-btn-secondary">Retour à la ville</Link>
                        </div>
                    </div>
                ) : questions.length > 0 && currentQuestion ? (
                    <div className="mc-card" style={{ padding: '1.75rem', background: 'rgba(9,14,30,0.92)' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                            <span>Laboratoire</span>
                            <span>Énigme {currentIndex + 1} / {questions.length}</span>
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
                                <button type="button" className="mc-btn" disabled={submitting || answeredCount < questions.length} onClick={handleSubmit}>
                                    {submitting ? 'Validation...' : 'Terminer et soumettre'}
                                </button>
                            )}
                        </div>
                    </div>
                ) : null}
            </div>
        </div>
    );
}