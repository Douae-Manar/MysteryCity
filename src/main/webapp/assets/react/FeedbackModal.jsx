// FeedbackModal.jsx — Modale React post-partie : donnez votre feedback
// Montée sur #feedback-modal-root dans result.jsp
// Apparaît automatiquement après chaque jeu terminé.
// X = fermer et continuer vers le jeu suivant.
const { useState: useStateM, useEffect: useEffectM } = React;

function FeedbackModal() {
    const container = document.getElementById('feedback-modal-root');
    const ctx = {
        game: container?.dataset.game || '',
        challenge: container?.dataset.challenge || '',
        score: container?.dataset.score || '',
        username: container?.dataset.username || ''
    };
    const hasContext = !!(ctx.game || ctx.challenge || ctx.score);

    const [open, setOpen] = useStateM(true);
    const [rating, setRating] = useStateM(0);
    const [hover, setHover] = useStateM(0);
    const [message, setMessage] = useStateM('');
    const [submitting, setSubmitting] = useStateM(false);
    const [done, setDone] = useStateM(false);

    // Petit délai pour laisser la page résultat s'afficher d'abord
    useEffectM(() => {
        const t = setTimeout(() => setOpen(true), 600);
        return () => clearTimeout(t);
    }, []);

    if (!open) return null;

    const buildContextLine = () => {
        const parts = [];
        if (ctx.challenge) parts.push(ctx.challenge);
        if (ctx.game) parts.push(ctx.game);
        if (ctx.score !== '') parts.push('Score ' + ctx.score + '/100');
        return parts.join(' — ');
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (!message.trim() && !rating) return;
        setSubmitting(true);

        let fullMessage = message;
        if (hasContext) fullMessage = '[Avis post-partie : ' + buildContextLine() + ']\n\n' + fullMessage;
        if (ctx.username) fullMessage = '[Joueur : ' + ctx.username + ']\n' + fullMessage;

        const formData = new FormData();
        formData.append('visitorName', ctx.username || '');
        formData.append('visitorEmail', '');
        formData.append('category', 'GENERAL');
        formData.append('rating', rating ? String(rating) : '');
        formData.append('message', fullMessage || '(avis sans texte)');

        try {
            await fetch('/mysterycity/feedback', { method: 'POST', body: formData });
            setDone(true);
            setTimeout(() => setOpen(false), 1200);
        } catch (err) {
            // silencieux : on ferme quand même pour ne pas bloquer le joueur
            setOpen(false);
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <div className="feedback-modal-overlay" onClick={() => setOpen(false)}>
            <div className="feedback-modal" onClick={e => e.stopPropagation()}>
                <button type="button" className="feedback-modal-close" onClick={() => setOpen(false)} aria-label="Fermer">✕</button>

                {done ? (
                    <div className="feedback-modal-done">
                        <span className="done-emoji">⭐</span>
                        <h2>Merci pour votre avis !</h2>
                        <p>Votre feedback nous aide à améliorer Mystery City.</p>
                    </div>
                ) : (
                    <>
                        <div className="feedback-modal-header">
                            <span className="feedback-modal-icon">
                                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                                    <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4 7.6 4 0 0 1-3.8-6.6A8.38 8.38 0 0 1 3.8-7.6 8.5 8.5 0 0 1 4-7.6"/>
                                    <path d="M12 12a4 4 0 1 0 4 4 4 4 0 0 0 4-4"/>
                                </svg>
                            </span>
                            <h2>Donnez votre feedback</h2>
                            <p>{hasContext ? 'Comment s\'est passée cette étape ?' : 'Votre avis compte pour nous.'}</p>
                        </div>

                        {hasContext && (
                            <div className="feedback-context-banner">
                                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                                    <circle cx="12" cy="12" r="10"/>
                                    <polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>
                                </svg>
                                <span>{buildContextLine()}</span>
                            </div>
                        )}

                        <form onSubmit={handleSubmit} className="feedback-modal-form">
                            <div className="form-group">
                                <label>Votre note</label>
                                <div className="rating-stars rating-stars-lg">
                                    {[1, 2, 3, 4].map(n => (
                                        <button key={n} type="button"
                                                className={`rating-star ${n <= (hover || rating) ? 'active' : ''}`}
                                                onMouseEnter={() => setHover(n)}
                                                onMouseLeave={() => setHover(0)}
                                                onClick={() => setRating(rating === n ? 0 : n)}>
                                            ★
                                        </button>
                                    ))}
                                </div>
                            </div>

                            <div className="form-group">
                                <label htmlFor="modal-message">Votre avis</label>
                                <textarea id="modal-message" rows="3"
                                          value={message}
                                          onChange={e => setMessage(e.target.value)}
                                          placeholder="Décrivez votre expérience..." />
                            </div>

                            <div className="feedback-actions">
                                <button type="submit" className="btn-primary" disabled={submitting}>
                                    {submitting ? 'Envoi...' : 'Envoyer'}
                                </button>
                                <button type="button" className="btn-secondary" onClick={() => setOpen(false)}>
                                    Passer
                                </button>
                            </div>
                        </form>
                    </>
                )}
            </div>
        </div>
    );
}

const modalRoot = ReactDOM.createRoot(document.getElementById('feedback-modal-root'));
modalRoot.render(<FeedbackModal />);
