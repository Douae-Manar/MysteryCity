import { useState } from 'react';
import { toast } from 'sonner';
import { Star } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';

/**
 * Avis de fin de partie solo : note 1-5 étoiles + commentaire optionnel.
 * POST /api/feedback/game { gameType, rating, comment } — pas de sessionId.
 * `gameType` : QUIZ | MEMORY | ENIGME | TRAITOR | ESCAPE_ROOM | ARENA.
 */
export function GameRating({ gameType }: { gameType: string }) {
    const [rating, setRating] = useState(0);
    const [comment, setComment] = useState('');
    const [sending, setSending] = useState(false);
    const [done, setDone] = useState(false);

    const submit = async () => {
        if (rating < 1) {
            toast.error('Choisis une note de 1 à 5 étoiles');
            return;
        }
        setSending(true);
        try {
            await apiFetch('/feedback/game', {
                method: 'POST',
                body: JSON.stringify({ gameType, rating, comment: comment.trim() || undefined }),
            });
            setDone(true);
            toast.success('Merci pour ton avis !');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Envoi de l\'avis impossible');
        } finally {
            setSending(false);
        }
    };

    if (done) {
        return (
            <p style={{ margin: '0.75rem 0 0', color: '#86efac', fontSize: '0.88rem' }}>
                ⭐ Merci, ton avis a été enregistré.
            </p>
        );
    }

    return (
        <div
            style={{
                marginTop: '1rem',
                padding: '0.8rem 0.9rem',
                borderRadius: 12,
                background: 'rgba(15,23,42,0.75)',
                border: '1px solid rgba(245,197,66,0.35)',
                maxWidth: 420,
                marginLeft: 'auto',
                marginRight: 'auto',
            }}
        >
            <div style={{ color: '#f5c542', fontWeight: 700, fontSize: '0.9rem', marginBottom: 6 }}>
                ⭐ Évalue ce jeu
            </div>
            <div style={{ display: 'flex', gap: 6, justifyContent: 'center', marginBottom: 8 }}>
                {[1, 2, 3, 4, 5].map((n) => (
                    <button
                        key={n}
                        type="button"
                        onClick={() => setRating(n)}
                        aria-label={`${n} étoile${n > 1 ? 's' : ''}`}
                        style={{
                            background: 'none',
                            border: 'none',
                            cursor: 'pointer',
                            padding: 2,
                            color: n <= rating ? '#f5c542' : '#475569',
                            transition: 'color .15s, transform .15s',
                            transform: n <= rating ? 'scale(1.15)' : 'scale(1)',
                        }}
                    >
                        <Star size={24} fill={n <= rating ? '#f5c542' : 'none'} />
                    </button>
                ))}
            </div>
            <textarea
                className="mc-input"
                rows={2}
                maxLength={500}
                placeholder="Un commentaire ? (optionnel)"
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                style={{ width: '100%', resize: 'vertical', marginBottom: 8 }}
            />
            <div style={{ display: 'flex', gap: 8 }}>
                <button
                    type="button"
                    className="mc-btn"
                    disabled={sending || rating < 1}
                    onClick={submit}
                    style={{ flex: 1 }}
                >
                    {sending ? 'Envoi...' : 'Envoyer mon avis'}
                </button>
                <button
                    type="button"
                    className="mc-btn-secondary"
                    disabled={sending}
                    onClick={() => setDone(true)}
                >
                    Passer
                </button>
            </div>
        </div>
    );
}
