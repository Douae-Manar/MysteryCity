import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, BookOpen, CheckCircle2, Trophy } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface QuizQuestion {
    id: number | string;
    question?: string;
    prompt?: string;
    options?: string[];
    choices?: string[];
}

interface QuizStartResponse {
    attemptId?: number | string;
    sessionId?: number | string;
    questions?: QuizQuestion[];
}

interface QuizSubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
    correctCount?: number;
    totalQuestions?: number;
}

const FALLBACK_CATEGORIES = [
    'Culture Générale',
    'Sciences & Mystères',
    'Histoire & Légendes',
    'Logique & Déduction',
];

export function QuizPage() {
    const { refreshUser } = useAuth();
    const [categories, setCategories] = useState<string[]>(FALLBACK_CATEGORIES);
    const [selectedCategory, setSelectedCategory] = useState<string>(FALLBACK_CATEGORIES[0]);
    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [questions, setQuestions] = useState<QuizQuestion[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<QuizSubmitResponse | null>(null);

    useEffect(() => {
        apiFetch<any>('/quiz/categories')
            .then((res) => {
                const list = Array.isArray(res)
                    ? res.map((item) => (typeof item === 'string' ? item : item?.name || item?.category || '')).filter(Boolean)
                    : [];
                if (list.length > 0) {
                    setCategories(list);
                    setSelectedCategory(list[0]);
                }
            })
            .catch(() => {
                // Garde les catégories par défaut en cas de repli
            });
    }, []);

    const startQuiz = async (category: string) => {
        setSelectedCategory(category);
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);

        try {
            const data = await apiFetch<QuizStartResponse>('/quiz/start', {
                method: 'POST',
                body: JSON.stringify({ category }),
            });
            const qs = Array.isArray(data?.questions) ? data.questions : [];
            if (qs.length === 0) {
                toast.info('Aucune question reçue pour cette catégorie.');
                setQuestions([]);
            } else {
                setSessionId(data?.attemptId ?? data?.sessionId ?? null);
                setQuestions(qs);
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de démarrer le quiz.');
        } finally {
            setLoading(false);
        }
    };

    const currentQuestion = questions[currentIndex];
    const questionKey = currentQuestion ? String(currentQuestion.id ?? currentIndex) : '';
    const choices = currentQuestion?.options || currentQuestion?.choices || [];

    const handleSelectAnswer = (choice: string) => {
        if (!questionKey) return;
        setAnswers((prev) => ({ ...prev, [questionKey]: choice }));
    };

    const handleSubmitQuiz = async () => {
        setSubmitting(true);
        try {
            const payload = {
                sessionId,
                attemptId: sessionId,
                category: selectedCategory,
                answers,
            };
            const res = await apiFetch<QuizSubmitResponse>('/quiz/submit', {
                method: 'POST',
                body: JSON.stringify(payload),
            });
            setResult(res ?? {});
            await refreshUser();
            toast.success('Quiz terminé !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur lors de la soumission du quiz.');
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
                    minHeight: 160,
                    display: 'flex',
                    alignItems: 'flex-end',
                }}
            >
                <img
                    src="/images/04_fond_room_bibliotheque_globe.png"
                    alt="Bibliothèque du Quiz"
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
                        <BookOpen size={16} /> BIBLIOTHÈQUE · NIVEAU 1
                    </div>
                    <h1 style={{ margin: '0.3rem 0 0', fontSize: '1.8rem' }}>Quiz de Mystery City</h1>
                </div>
            </div>

            {!result && questions.length === 0 && (
                <div className="mc-card" style={{ padding: '1.5rem' }}>
                    <h3 style={{ marginTop: 0 }}>Choisissez une catégorie</h3>
                    <div
                        style={{
                            display: 'grid',
                            gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
                            gap: '0.9rem',
                            marginBottom: '1.25rem',
                        }}
                    >
                        {categories.map((cat) => {
                            const active = cat === selectedCategory;
                            return (
                                <button
                                    key={cat}
                                    type="button"
                                    onClick={() => setSelectedCategory(cat)}
                                    className={active ? 'mc-btn' : 'mc-btn-secondary'}
                                    style={{ textAlign: 'left' }}
                                >
                                    {cat}
                                </button>
                            );
                        })}
                    </div>

                    <button
                        type="button"
                        className="mc-btn"
                        disabled={loading}
                        onClick={() => startQuiz(selectedCategory)}
                    >
                        {loading ? 'Préparation des questions...' : `Lancer le quiz : ${selectedCategory}`}
                    </button>
                </div>
            )}

            {!result && questions.length > 0 && currentQuestion && (
                <div className="mc-card" style={{ padding: '1.75rem' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                        <span>Catégorie : <strong style={{ color: '#f5c542' }}>{selectedCategory}</strong></span>
                        <span>Question {currentIndex + 1} / {questions.length}</span>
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
                                    onClick={() => handleSelectAnswer(choice)}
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
                                onClick={handleSubmitQuiz}
                            >
                                {submitting ? 'Validation...' : 'Terminer et soumettre'}
                            </button>
                        )}
                    </div>
                </div>
            )}

            {result && (
                <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                    <Trophy size={42} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                    <h2 style={{ margin: '0 0 0.5rem' }}>Résultat du Quiz</h2>
                    <p style={{ color: '#cbd5e1', fontSize: '1.05rem' }}>
                        Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                        {typeof result.xpEarned === 'number' && (
                            <> · XP gagné : <strong style={{ color: '#22c55e' }}>+{result.xpEarned} XP</strong></>
                        )}
                    </p>

                    <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.5rem', flexWrap: 'wrap' }}>
                        <button
                            type="button"
                            className="mc-btn"
                            onClick={() => {
                                setResult(null);
                                setQuestions([]);
                            }}
                        >
                            Nouvelle catégorie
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