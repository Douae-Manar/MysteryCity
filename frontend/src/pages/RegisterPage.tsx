import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { KeyRound, Lock, Mail, Sparkles, UserPlus } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

const GOOGLE_AUTH_URL = 'http://localhost:8080/mysterycity/api/auth/oauth/google';

export function RegisterPage() {
    const { refreshUser } = useAuth();
    const navigate = useNavigate();
    const [username, setUsername] = useState('');
    const [email, setEmail] = useState('');
    const [password, setPassword] = useState('');
    const [errorDetail, setErrorDetail] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setErrorDetail(null);
        setLoading(true);
        try {
            await apiFetch('/auth/register', {
                method: 'POST',
                body: JSON.stringify({
                    username: username.trim(),
                    email: email.trim(),
                    password,
                }),
            });
            await refreshUser();
            toast.success('Compte créé');
            navigate('/city');
        } catch (err) {
            const msg =
                err instanceof ApiError
                    ? `(${err.status}) ${err.message}`
                    : 'Inscription impossible';
            setErrorDetail(msg);
            toast.error(msg);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(5, 9, 22, 0.72), rgba(5, 9, 22, 0.88)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                padding: '2rem 1rem',
            }}
        >
            <div
                className="mc-card"
                style={{
                    width: '100%',
                    maxWidth: 460,
                    padding: '2rem',
                    background: 'rgba(9, 14, 30, 0.92)',
                    border: '1px solid rgba(245, 197, 66, 0.35)',
                }}
            >
                <div style={{ textAlign: 'center', marginBottom: '1.25rem' }}>
                    <img
                        src="/01_logo_mystery_city.png"
                        alt="Mystery City"
                        style={{ width: 96, height: 96, objectFit: 'contain', margin: '0 auto 0.5rem', display: 'block', borderRadius: 14 }}
                    />
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontSize: '0.8rem', fontWeight: 700 }}>
                        <Sparkles size={14} /> NOUVEL EXPLORATEUR
                    </div>
                    <h1 style={{ margin: '0.3rem 0 0.2rem', fontSize: '1.7rem' }}>Inscription</h1>
                </div>

                {errorDetail && (
                    <div
                        style={{
                            marginBottom: '0.9rem',
                            padding: '0.65rem 0.85rem',
                            borderRadius: 10,
                            background: 'rgba(239, 68, 68, 0.16)',
                            border: '1px solid rgba(239, 68, 68, 0.5)',
                            color: '#fecaca',
                            fontSize: '0.85rem',
                        }}
                    >
                        {errorDetail}
                    </div>
                )}

                <a
                    href={GOOGLE_AUTH_URL}
                    style={{
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        gap: 10,
                        padding: '0.82rem 1rem',
                        borderRadius: 12,
                        background: '#ffffff',
                        color: '#0f172a',
                        fontWeight: 700,
                        textDecoration: 'none',
                        marginBottom: '1.1rem',
                        border: '1px solid rgba(245, 197, 66, 0.5)',
                    }}
                >
                    <KeyRound size={18} />
                    Continuer avec Google
                </a>

                <div
                    style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: 10,
                        color: '#64748b',
                        fontSize: '0.8rem',
                        marginBottom: '1rem',
                    }}
                >
                    <div style={{ flex: 1, height: 1, background: 'rgba(148,163,184,0.25)' }} />
                    <span>OU AVEC COMPTE</span>
                    <div style={{ flex: 1, height: 1, background: 'rgba(148,163,184,0.25)' }} />
                </div>

                <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '0.9rem' }}>
                    <label style={{ display: 'flex', flexDirection: 'column', gap: 6, fontSize: '0.9rem' }}>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#cbd5e1' }}>
              <UserPlus size={15} /> Pseudo
            </span>
                        <input
                            className="mc-input"
                            type="text"
                            required
                            pattern="[A-Za-z0-9_-]{3,50}"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            placeholder="ex. manar_douae"
                        />
                    </label>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: 6, fontSize: '0.9rem' }}>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#cbd5e1' }}>
              <Mail size={15} /> Adresse e-mail
            </span>
                        <input
                            className="mc-input"
                            type="email"
                            required
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            placeholder="nom@exemple.com"
                        />
                    </label>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: 6, fontSize: '0.9rem' }}>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#cbd5e1' }}>
              <Lock size={15} /> Mot de passe
            </span>
                        <input
                            className="mc-input"
                            type="password"
                            required
                            minLength={6}
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            placeholder="••••••••"
                        />
                    </label>

                    <button type="submit" className="mc-btn" disabled={loading}>
                        {loading ? 'Création...' : 'Créer mon compte'}
                    </button>
                </form>

                <p style={{ textAlign: 'center', margin: '1.15rem 0 0', color: '#94a3b8', fontSize: '0.9rem' }}>
                    Déjà un compte ?{' '}
                    <Link to="/login" style={{ color: '#f5c542', fontWeight: 700 }}>
                        Se connecter
                    </Link>
                </p>
            </div>
        </div>
    );
}