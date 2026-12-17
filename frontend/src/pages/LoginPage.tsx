import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../api/client';

export function LoginPage() {
    const { login } = useAuth();
    const navigate = useNavigate();
    const location = useLocation();
    const from = (location.state as { from?: string } | null)?.from || '/city';

    const [username, setUsername] = useState('');
    const [password, setPassword] = useState('');
    const [errorMsg, setErrorMsg] = useState<string | null>(null);
    const [submitting, setSubmitting] = useState(false);

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setErrorMsg(null);

        if (!username.trim() || !password) {
            setErrorMsg('Veuillez renseigner votre pseudo/e-mail et votre mot de passe.');
            return;
        }

        setSubmitting(true);
        try {
            await login(username.trim(), password);
            toast.success('Connexion réussie !');
            navigate(from, { replace: true });
        } catch (err) {
            if (err instanceof ApiError && err.status === 401) {
                setErrorMsg('Identifiants invalides. Vérifiez votre pseudo/e-mail et mot de passe.');
            } else if (err instanceof ApiError) {
                setErrorMsg(err.message);
            } else {
                setErrorMsg('Impossible de contacter le serveur.');
            }
        } finally {
            setSubmitting(false);
        }
    };

    const handleGoogleLogin = () => {
        window.location.href = '/mysterycity/api/auth/oauth/google';
    };

    return (
        <div style={{ maxWidth: 440, margin: '3rem auto', padding: '0 1.25rem' }}>
            <div className="mc-card" style={{ padding: '2rem' }}>
                <h2 style={{ margin: '0 0 0.4rem', fontSize: '1.6rem' }}>Connexion</h2>
                <p style={{ color: '#94a3b8', margin: '0 0 1.5rem', fontSize: '0.92rem' }}>
                    Connectez-vous pour explorer Mystery City et gagner de l&apos;XP.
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
                            Pseudo ou adresse e-mail
                        </label>
                        <input
                            className="mc-input"
                            type="text"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            placeholder="ex. manar_douae"
                            autoComplete="username"
                        />
                    </div>

                    <div>
                        <label style={{ display: 'block', marginBottom: 6, fontSize: '0.88rem', color: '#cbd5e1' }}>
                            Mot de passe
                        </label>
                        <input
                            className="mc-input"
                            type="password"
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            placeholder="••••••••"
                            autoComplete="current-password"
                        />
                    </div>

                    <button type="submit" className="mc-btn" disabled={submitting} style={{ marginTop: '0.3rem' }}>
                        {submitting ? 'Connexion en cours...' : 'Se connecter'}
                    </button>
                </form>

                <div style={{ marginTop: '1rem' }}>
                    <button
                        type="button"
                        onClick={handleGoogleLogin}
                        className="mc-btn-secondary"
                        style={{ width: '100%' }}
                    >
                        Continuer avec Google
                    </button>
                </div>

                <p style={{ marginTop: '1.25rem', marginBottom: 0, fontSize: '0.88rem', color: '#94a3b8', textAlign: 'center' }}>
                    Pas encore de compte ?{' '}
                    <Link to="/register" style={{ color: '#f5c542', fontWeight: 600 }}>
                        S&apos;inscrire
                    </Link>
                </p>
            </div>
        </div>
    );
}