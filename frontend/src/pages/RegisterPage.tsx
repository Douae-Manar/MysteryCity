import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../api/client';

export function RegisterPage() {
    const { register } = useAuth();
    const navigate = useNavigate();

    const [username, setUsername] = useState('');
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [errorMsg, setErrorMsg] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setErrorMsg(null);

        if (username.trim().length < 3) {
            setErrorMsg('Le pseudo doit contenir au moins 3 caractères.');
            return;
        }
        if (!email.includes('@')) {
            setErrorMsg('Veuillez entrer une adresse e-mail valide.');
            return;
        }
        if (password.length < 6) {
            setErrorMsg('Le mot de passe doit contenir au moins 6 caractères.');
            return;
        }

        setSubmitting(true);
        try {
            await register(username.trim(), email.trim(), password);
            toast.success('Compte créé avec succès !');
            navigate('/city', { replace: true });
        } catch (err) {
            if (err instanceof ApiError && err.status === 409) {
                setErrorMsg('Ce pseudo ou cette adresse e-mail est déjà utilisé.');
            } else if (err instanceof ApiError) {
                setErrorMsg(err.message);
            } else {
                setErrorMsg('Impossible de contacter le serveur.');
            }
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <div style={{ maxWidth: 440, margin: '3rem auto', padding: '0 1.25rem' }}>
            <div className="mc-card" style={{ padding: '2rem' }}>
                <h2 style={{ margin: '0 0 0.4rem', fontSize: '1.6rem' }}>Inscription</h2>
                <p style={{ color: '#94a3b8', margin: '0 0 1.5rem', fontSize: '0.92rem' }}>
                    Créez votre profil pour commencer l&apos;aventure Mystery City.
                </p>

                {errorMsg && (
                    <div
                        style={{
                            background: 'rgba(239, 68, 68, 0.15)',
                            border: '1px solid rgba(239, 68, 68, 0.45)',
                            color: '#fca5a5',
                            padding: '0.75rem 0.9rem',
                            borderRadius: 10,
                            marginBottom: '1rem',
                            fontSize: '0.9rem',
                        }}
                    >
                        {errorMsg}
                    </div>
                )}

                <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                    <div>
                        <label style={{ display: 'block', marginBottom: 6, fontSize: '0.88rem', color: '#cbd5e1' }}>
                            Pseudo
                        </label>
                        <input
                            className="mc-input"
                            type="text"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            placeholder="ex. manar_douae"
                        />
                    </div>

                    <div>
                        <label style={{ display: 'block', marginBottom: 6, fontSize: '0.88rem', color: '#cbd5e1' }}>
                            Adresse e-mail
                        </label>
                        <input
                            className="mc-input"
                            type="email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            placeholder="manar@exemple.com"
                        />
                    </div>

                    <div>
                        <label style={{ display: 'block', marginBottom: 6, fontSize: '0.88rem', color: '#cbd5e1' }}>
                            Mot de passe (min. 6 caractères)
                        </label>
                        <input
                            className="mc-input"
                            type="password"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            placeholder="••••••••"
                        />
                    </div>

                    <button type="submit" className="mc-btn" disabled={submitting} style={{ marginTop: '0.3rem' }}>
                        {submitting ? 'Création du compte...' : 'Créer mon compte'}
                    </button>
                </form>

                <p style={{ marginTop: '1.25rem', marginBottom: 0, fontSize: '0.88rem', color: '#94a3b8', textAlign: 'center' }}>
                    Déjà inscrit ?{' '}
                    <Link to="/login" style={{ color: '#f5c542', fontWeight: 600 }}>
                        Se connecter
                    </Link>
                </p>
            </div>
        </div>
    );
}