// FeedbackApp.jsx — Composant React pour le feedback (visiteur + post-partie)
// Utilise React hooks (useState). Monté sur #feedback-container dans feedback.jsp
const { useState, useEffect } = React;

function FeedbackApp() {
    const container = document.getElementById('feedback-container');
    // Contexte optionnel venant de la page résultat (après une partie)
    const context = {
        game: container?.dataset.game || '',
        challenge: container?.dataset.challenge || '',
        score: container?.dataset.score || '',
        resultId: container?.dataset.resultId || '',
        username: container?.dataset.username || ''
    };
    const hasContext = !!(context.game || context.challenge || context.score);

    const [form, setForm] = useState({
        visitorName: context.username || '',
        visitorEmail: '',
        category: hasContext ? 'GENERAL' : '',
        rating: '',
        message: ''
    });
    const [submitting, setSubmitting] = useState(false);
    const [success, setSuccess] = useState(false);
    const [error, setError] = useState(null);

    const update = (name, value) => setForm(f => ({ ...f, [name]: value }));

    const buildContextLine = () => {
        const parts = [];
        if (context.challenge) parts.push(context.challenge);
        if (context.game) parts.push(context.game);
        if (context.score !== '') parts.push('Score ' + context.score + '/100');
        return parts.join(' — ');
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        setSubmitting(true); setError(null); setSuccess(false);

        let message = form.message;
        if (hasContext) {
            message = '[Avis post-partie : ' + buildContextLine() + ']\n\n' + message;
        }
        if (context.username) {
            message = '[Joueur : ' + context.username + ']\n' + message;
        }

        const formData = new FormData();
        formData.append('visitorName', form.visitorName);
        formData.append('visitorEmail', form.visitorEmail);
        formData.append('category', form.category);
        formData.append('rating', form.rating);
        formData.append('message', message);

        try {
            const response = await fetch('/mysterycity/feedback', { method: 'POST', body: formData });
            if (response.ok) {
                setSuccess(true);
                setForm(f => ({ ...f, visitorEmail: '', rating: '', message: '' }));
            } else {
                setError("Erreur lors de l'envoi du feedback");
            }
        } catch (err) {
            setError('Erreur de connexion');
        } finally {
            setSubmitting(false);
        }
    };

    const StarRating = () => (
        <div className="rating-stars">
            {[5, 4, 3, 2, 1].map(n => (
                <button key={n} type="button"
                        className={`rating-star ${form.rating == n ? 'active' : ''}`}
                        onClick={() => update('rating', form.rating == n ? '' : String(n))}
                        title={n + ' étoile' + (n > 1 ? 's' : '')}>
                    ★
                </button>
            ))}
        </div>
    );

    return (
        <div className="feedback-card">
            <div className="feedback-header">
                <span className="feedback-icon">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4 7.6 4 0 0 1-3.8-6.6A8.38 8.38 0 0 1 3.8-7.6 8.5 8.5 0 0 1 4-7.6"/>
                        <path d="M12 12a4 4 0 1 0 4 4 4 4 0 0 0 4-4"/>
                    </svg>
                </span>
                <h1>{hasContext ? 'Évaluez cette étape' : 'Feedback Visiteur'}</h1>
                <p>{hasContext ? 'Dites-nous ce que vous avez pensé de cette partie.' : 'Partagez votre avis sur Mystery City'}</p>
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

            {success && <div className="alert alert-success">Merci pour votre feedback !</div>}
            {error && <div className="alert alert-error">{error}</div>}

            <form className="feedback-form" onSubmit={handleSubmit}>
                {context.username ? (
                    <div className="form-group">
                        <label>Joueur</label>
                        <input type="text" value={form.visitorName} disabled className="input-disabled" />
                    </div>
                ) : (
                    <div className="form-group">
                        <label htmlFor="visitorName">Nom (optionnel)</label>
                        <input type="text" id="visitorName" name="visitorName"
                               value={form.visitorName}
                               onChange={e => update('visitorName', e.target.value)}
                               placeholder="Votre nom" />
                    </div>
                )}

                <div className="form-group">
                    <label htmlFor="visitorEmail">Email (optionnel)</label>
                    <input type="email" id="visitorEmail" name="visitorEmail"
                           value={form.visitorEmail}
                           onChange={e => update('visitorEmail', e.target.value)}
                           placeholder="votre@email.com" />
                </div>

                <div className="form-group">
                    <label htmlFor="category">Catégorie *</label>
                    <select id="category" name="category" value={form.category} required
                            onChange={e => update('category', e.target.value)}>
                        <option value="">-- Choisir --</option>
                        <option value="BUG">Bug / Problème</option>
                        <option value="SUGGESTION">Suggestion</option>
                        <option value="GENERAL">Général</option>
                    </select>
                </div>

                <div className="form-group">
                    <label>Note (1-5, optionnel)</label>
                    <StarRating />
                </div>

                <div className="form-group">
                    <label htmlFor="message">Message *</label>
                    <textarea id="message" name="message" rows="5"
                              value={form.message}
                              onChange={e => update('message', e.target.value)}
                              placeholder="Décrivez votre feedback..." required />
                </div>

                <div className="feedback-actions">
                    <button type="submit" className="btn-primary" disabled={submitting}>
                        {submitting ? 'Envoi en cours...' : 'Envoyer le feedback'}
                    </button>
                    {context.resultId && (
                        <a href={`/mysterycity/result?id=${context.resultId}`} className="btn-secondary">
                            Retour au résultat
                        </a>
                    )}
                    <a href="/mysterycity/" className="btn-secondary">Retour à l'accueil</a>
                </div>
            </form>
        </div>
    );
}

// Montage React
const root = ReactDOM.createRoot(document.getElementById('feedback-container'));
root.render(<FeedbackApp />);
