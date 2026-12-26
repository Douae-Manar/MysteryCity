import { useMemo, useState, useEffect, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, BookOpen, CheckCircle2, Eye, Lock, Trophy, XCircle } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { TopicSelector, type TopicSelection } from '../components/TopicSelector';
import { GameRating } from '../components/GameRating';

interface QuizQuestion {
    id: number | string;
    question?: string;
    questionText?: string;
    prompt?: string;
    imageUrl?: string;
    options?: string[] | Record<string, string>;
    choices?: string[] | Record<string, string>;
}

interface QuizStartResponse {
    attemptId?: number | string;
    sessionId?: number | string;
    timeLimit?: number;
    questions?: QuizQuestion[];
}

interface QuizSubmitResponse {
    score?: number;
    xpEarned?: number;
    passed?: boolean;
    correctAnswers?: number;
    correctCount?: number;
    totalQuestions?: number;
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

export function QuizPage() {
    const { refreshUser, isGuest } = useAuth();
    const navigate = useNavigate();
    const [selectedCategory, setSelectedCategory] = useState<string>('CULTURE');
    const [topicSelection, setTopicSelection] = useState<TopicSelection>({
        domain: 'Programmation',
        subtopic: 'Java',
    });
    const [sessionId, setSessionId] = useState<number | string | null>(null);
    const [questions, setQuestions] = useState<QuizQuestion[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [answers, setAnswers] = useState<Record<string, string>>({});
    const [loading, setLoading] = useState(false);
    const [submitting, setSubmitting] = useState(false);
    const [result, setResult] = useState<QuizSubmitResponse | null>(null);
    const [timeLeft, setTimeLeft] = useState(30);
    const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
    // Le timeout appelle la DERNIÈRE version du submit via ref — sans ça,
    // la closure de setInterval capturait answers={} et sessionId périmés,
    // la soumission échouait et les questions restaient affichées.
    const submitRef = useRef<() => void>(() => {});
    const timeoutFiredRef = useRef(false);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    // Le thème libre part à l'IA via ?topic= ; la catégorie sert de fallback BDD
    // et de filtre côté serveur. On la déduit du domaine choisi.
    const categoryForTopic = (domain: string): string => {
        const d = domain.toLowerCase();
        if (d.includes('programm')) return 'PROGRAMMATION';
        if (d.includes('science') || d.includes('math')) return 'SCIENCES';
        if (d.includes('pays') || d.includes('géograph') || d.includes('drapea')) return 'PAYS_DRAPEAUX';
        return 'CULTURE';
    };

    const startQuiz = async (category: string, customTopic?: string) => {
        if (isGuest) {
            toast.info('Connectez-vous pour lancer un quiz et gagner de l’XP.');
            return;
        }
        const topic = customTopic && customTopic.trim().length > 0 ? customTopic.trim() : null;
        const displayLabel = topic ?? category;
        const cat = topic ? categoryForTopic(topic.split('—')[0].trim() || topic) : category;
        setSelectedCategory(displayLabel);
        setLoading(true);
        setResult(null);
        setAnswers({});
        setCurrentIndex(0);
        setTimeLeft(30);
        timeoutFiredRef.current = false;

        try {
            const query = topic
                ? `/solo/quiz/start?category=${encodeURIComponent(cat)}&topic=${encodeURIComponent(topic)}`
                : `/solo/quiz/start?category=${encodeURIComponent(category)}`;

            const data = await apiFetch<QuizStartResponse>(query, { method: 'POST' });
            const qs = Array.isArray(data?.questions) ? data.questions : [];
            if (qs.length === 0) {
                toast.info('Aucune question reçue pour ce thème.');
                setQuestions([]);
            } else {
                setSessionId(data?.attemptId ?? data?.sessionId ?? null);
                setQuestions(qs);
                // Durée du défi configurée par l'admin (challenge.timeLimit)
                // — fallback 30 s si le serveur n'en renvoie pas.
                const limite = typeof data?.timeLimit === 'number' && data.timeLimit > 0
                    ? data.timeLimit : 30;
                setTimeLeft(limite);
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de démarrer le quiz.');
        } finally {
            setLoading(false);
        }
    };

    // Minuteur : descend jusqu'à 0, puis un effet dédié soumet — jamais
    // d'appel async dans l'updater setState (closure périmée).
    useEffect(() => {
        if (questions.length === 0 || result) return;
        timerRef.current = setInterval(() => {
            setTimeLeft((prev) => (prev <= 1 ? 0 : prev - 1));
        }, 1000);
        return () => {
            if (timerRef.current) clearInterval(timerRef.current);
        };
    }, [questions.length, result]);

    // Temps écoulé → soumission directe, une seule fois (feedback comme
    // les autres jeux). submitRef garantit les réponses les plus récentes.
    useEffect(() => {
        submitRef.current = () => { void handleSubmitQuiz(); };
    });

    useEffect(() => {
        if (timeLeft === 0 && questions.length > 0 && !result
                && sessionId && !timeoutFiredRef.current) {
            timeoutFiredRef.current = true;
            submitRef.current();
        }
    }, [timeLeft, questions.length, result, sessionId]);

    const handleGenerateFreeTopic = (selection: TopicSelection) => {
        const label = selection.subtopic ? `${selection.domain} — ${selection.subtopic}` : selection.domain;
        const cat = categoryForTopic(label.split('—')[0].trim() || label);
        startQuiz(cat, label);
    };

    const currentQuestion = questions[currentIndex];
    const questionKey = currentQuestion ? String(currentQuestion.id ?? currentIndex) : '';
    const choices = normalizeChoices(currentQuestion?.options ?? currentQuestion?.choices);
    const isObjectOptions =
        Boolean(currentQuestion?.options && !Array.isArray(currentQuestion.options)) ||
        Boolean(currentQuestion?.choices && !Array.isArray(currentQuestion.choices));

    const handleSelectAnswer = (value: string) => {
        if (!questionKey) return;
        setAnswers((prev) => ({ ...prev, [questionKey]: value }));
    };

    const handleSubmitQuiz = async () => {
        if (!sessionId) {
            toast.error('Session de quiz invalide.');
            return;
        }
        setSubmitting(true);
        try {
            const payload = {
                attemptId: sessionId,
                answers: Object.entries(answers)
                    .filter(([questionId, answer]) => Number.isFinite(Number(questionId)) && answer)
                    .map(([questionId, answer]) => ({
                        questionId: Number(questionId),
                        answer,
                    })),
            };
            // answers peut être vide (timeout sans réponse) → score 0,
            // le backend termine la tentative et le feedback s'affiche.
            const res = await apiFetch<QuizSubmitResponse>('/solo/quiz/submit', {
                method: 'POST',
                body: JSON.stringify(payload),
            });
            setResult(res ?? {});
            await refreshUser();
            if (res?.passed) {
                toast.success('Quiz réussi — défi gagné !');
            } else {
                toast.error('Quiz échoué — réessaie !');
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Erreur lors de la soumission du quiz.');
        } finally {
            setSubmitting(false);
        }
    };

    const answeredCount = Object.keys(answers).length;
    const avatarProgress =
        result
            ? 88
            : questions.length > 0
                ? Math.min(82, 8 + (answeredCount / questions.length) * 74)
                : 10;

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(7, 11, 25, 0.72), rgba(7, 11, 25, 0.88)), url('/04_fond_room_bibliotheque_globe.png')`,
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
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(7,11,25,0.75)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(245,197,66,0.35)' }}>
                        <BookOpen size={15} /> BIBLIOTHÈQUE · NIVEAU 1
                    </div>
                </div>

                {/* Scène interactive : l'avatar avance dans la bibliothèque */}
                <div
                    className="mc-card"
                    style={{
                        position: 'relative',
                        height: 210,
                        marginBottom: '1.5rem',
                        overflow: 'hidden',
                        border: '1px solid rgba(245, 197, 66, 0.45)',
                        backgroundImage: `linear-gradient(to top, rgba(7,11,25,0.82), rgba(7,11,25,0.25)), url('/04_fond_room_bibliotheque_globe.png')`,
                        backgroundSize: 'cover',
                        backgroundPosition: 'center',
                    }}
                >
                    <div style={{ position: 'absolute', top: 14, left: 16 }}>
                        <h1 style={{ margin: 0, fontSize: '1.65rem', textShadow: '0 2px 10px rgba(0,0,0,0.85)' }}>
                            Bibliothèque de Mystery City
                        </h1>
                        <p style={{ margin: '0.2rem 0 0', color: '#e2e8f0', fontSize: '0.9rem', textShadow: '0 2px 8px rgba(0,0,0,0.85)' }}>
                            {result
                                ? 'Bravo ! Votre avatar a atteint le globe de la connaissance.'
                                : questions.length > 0
                                    ? `Progression : ${answeredCount} / ${questions.length} réponses`
                                    : 'Choisissez un domaine pour faire avancer votre héros dans la bibliothèque.'}
                        </p>
                    </div>

                    {/* Piste lumineuse */}
                    <div
                        style={{
                            position: 'absolute',
                            left: '6%',
                            right: '6%',
                            bottom: 24,
                            height: 6,
                            borderRadius: 999,
                            background: 'rgba(148, 163, 184, 0.35)',
                        }}
                    >
                        <div
                            style={{
                                width: `${avatarProgress}%`,
                                height: '100%',
                                borderRadius: 999,
                                background: 'linear-gradient(90deg, #38bdf8, #f5c542)',
                                transition: 'width 0.45s ease',
                            }}
                        />
                    </div>

                    {/* Avatar mobile */}
                    <div
                        style={{
                            position: 'absolute',
                            bottom: 26,
                            left: `${avatarProgress}%`,
                            transform: 'translateX(-50%)',
                            transition: 'left 0.55s cubic-bezier(0.22, 1, 0.36, 1)',
                            textAlign: 'center',
                        }}
                    >
                        <img
                            src={activeAvatar.src}
                            alt={activeAvatar.label}
                            style={{
                                width: 88,
                                height: 88,
                                objectFit: 'contain',
                                filter: 'drop-shadow(0 8px 14px rgba(0,0,0,0.85))',
                            }}
                        />
                    </div>

                    {/* Objectif */}
                    <div
                        style={{
                            position: 'absolute',
                            right: 16,
                            bottom: 28,
                            width: 44,
                            height: 44,
                            borderRadius: '50%',
                            background: 'rgba(245, 197, 66, 0.2)',
                            border: '2px solid #f5c542',
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                        }}
                    >
                        <Trophy size={22} color="#f5c542" />
                    </div>
                </div>

                {isGuest && (
                    <div
                        className="mc-card"
                        style={{
                            padding: '2rem',
                            textAlign: 'center',
                            background: 'rgba(9, 14, 30, 0.9)',
                            borderColor: 'rgba(56, 189, 248, 0.45)',
                        }}
                    >
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Bibliothèque</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            En mode visiteur, vous pouvez découvrir la bibliothèque mais vous devez vous connecter pour lancer un quiz.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                )}

                {!isGuest && !result && questions.length === 0 && (
                    <TopicSelector
                        value={topicSelection}
                        onChange={setTopicSelection}
                        onGenerate={handleGenerateFreeTopic}
                        loading={loading}
                    />
                )}

                {!isGuest && !result && questions.length > 0 && currentQuestion && (
                    <div className="mc-card" style={{ padding: '1.75rem', background: 'rgba(9, 14, 30, 0.92)' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                            <span>Thème : <strong style={{ color: '#f5c542' }}>{selectedCategory}</strong></span>
                            <span>Question {currentIndex + 1} / {questions.length} · ⏱️ {timeLeft}s</span>
                        </div>

                        {currentQuestion.imageUrl && (
                            <div style={{ textAlign: 'center', marginBottom: '1rem' }}>
                                <img
                                    src={currentQuestion.imageUrl}
                                    alt="Image de la question"
                                    style={{
                                        width: 220,
                                        height: 'auto',
                                        borderRadius: 12,
                                        border: '1px solid rgba(245, 197, 66, 0.4)',
                                        boxShadow: '0 6px 18px rgba(0,0,0,0.5)',
                                        background: '#fff',
                                        padding: '0.5rem',
                                    }}
                                    onError={(e) => { (e.target as HTMLImageElement).style.display = 'none'; }}
                                />
                            </div>
                        )}

                        <h2 style={{ margin: '0 0 1.25rem', fontSize: '1.28rem', lineHeight: 1.45 }}>
                            {currentQuestion.questionText || currentQuestion.question || currentQuestion.prompt}
                        </h2>

                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem', marginBottom: '1.5rem' }}>
                            {choices.map((choice) => {
                                const isSelected = answers[questionKey] === choice.value;
                                return (
                                    <button
                                        key={choice.key}
                                        type="button"
                                        disabled={timeLeft === 0 || submitting}
                                        onClick={() => handleSelectAnswer(choice.value)}
                                        className={isSelected ? 'mc-btn' : 'mc-btn-secondary'}
                                        style={{
                                            textAlign: 'left',
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'space-between',
                                        }}
                                    >
                                        <span>
                                            {isObjectOptions && <strong>{choice.key}. </strong>}
                                            {choice.label}
                                        </span>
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
                                    disabled={submitting || answeredCount === 0}
                                    onClick={handleSubmitQuiz}
                                    title={answeredCount < questions.length ? `${questions.length - answeredCount} question(s) sans réponse seront comptées fausses` : undefined}
                                >
                                    {submitting ? 'Validation...' : 'Terminer et soumettre'}
                                </button>
                            )}
                        </div>
                    </div>
                )}

                {!isGuest && result && (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9, 14, 30, 0.92)' }}>
                        {result.passed ? (
                            <Trophy size={44} color="#f5c542" style={{ margin: '0 auto 0.75rem' }} />
                        ) : (
                            <XCircle size={44} color="#f87171" style={{ margin: '0 auto 0.75rem' }} />
                        )}
                        <h2 style={{ margin: '0 0 0.5rem', color: result.passed ? '#4ade80' : '#f87171' }}>
                            {result.passed ? '🎉 Quiz réussi — GAGNÉ !' : '❌ Quiz échoué'}
                        </h2>
                        <p style={{ color: '#cbd5e1', fontSize: '1.05rem' }}>
                            Score : <strong style={{ color: '#f5c542' }}>{result.score ?? 0}</strong>
                            {result.correctAnswers != null && result.totalQuestions != null && (
                                <> · <strong>{result.correctAnswers}/{result.totalQuestions}</strong> bonnes réponses</>
                            )}
                            {typeof result.xpEarned === 'number' && result.xpEarned > 0 && (
                                <> · XP gagné : <strong style={{ color: '#22c55e' }}>+{result.xpEarned} XP</strong></>
                            )}
                        </p>
                        {!result.passed && (
                            <p style={{ color: '#94a3b8', fontSize: '0.88rem', marginTop: 6 }}>
                                Réessaie pour débloquer la suite de la Bibliothèque.
                            </p>
                        )}

                        {/* Avis sur le jeu — facultatif, une note par partie */}
                        <GameRating gameType="QUIZ" />

                        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.85rem', marginTop: '1.5rem', flexWrap: 'wrap' }}>
                            <button
                                type="button"
                                className="mc-btn"
                                onClick={() => {
                                    setResult(null);
                                    setQuestions([]);
                                }}
                            >
                                Rejouer
                            </button>
                            {/* Niveau suivant : Forêt Memory des Runes (uniquement si réussi) */}
                            {result.passed && (
                                <Link to="/solo/memory" className="mc-btn" style={{ background: 'linear-gradient(135deg, #22c55e, #16a34a)' }}>
                                    Niveau suivant : Forêt
                                </Link>
                            )}
                            <Link to="/city" className="mc-btn-secondary">
                                Retourner à la ville
                            </Link>
                        </div>
                    </div>
                )}
            </div>
        </div>
    );
}