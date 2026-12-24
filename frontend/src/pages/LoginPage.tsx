import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Eye, KeyRound, Lock, Mail, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../api/client';

const GOOGLE_AUTH_URL = 'http://localhost:8080/mysterycity/api/auth/oauth/google';

export function LoginPage() {
    const { user, loading: authLoading, login, loginAsGuest } = useAuth();
    const navigate = useNavigate();
    const [identifier, setIdentifier] = useState('');
    const [password, setPassword] = useState('');
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        if (!authLoading && user) {
            navigate('/city', { replace: true });
        }
    }, [authLoading, user, navigate]);

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault();
        setLoading(true);
        try {
            await login(identifier.trim(), password);
            toast.success('Connexion réussie');
            navigate('/city', { replace: true });
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Identifiants invalides');
        } finally {
            setLoading(false);
        }
    };

    const handleGuest = () => {
        loginAsGuest();
        toast.info('Mode visiteur activé : découverte uniquement');
        navigate('/city', { replace: true });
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
                    background: 'rgba(9, 14, 30, 0.9)',
                    border: '1px solid rgba(245, 197, 66, 0.35)',
                    boxShadow: '0 24px 60px rgba(0, 0, 0, 0.65)',
                }}
            >
                <div style={{ textAlign: 'center', marginBottom: '1.35rem' }}>
                    <img
                        src="/01_logo_mystery_city.png"
                        alt="Mystery City"
                        style={{
                            width: 112,
                            height: 112,
                            objectFit: 'contain',
                            margin: '0 auto 0.65rem',
                            display: 'block',
                            borderRadius: 16,
                        }}
                    />
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontSize: '0.8rem', fontWeight: 700 }}>
                        <Sparkles size={14} /> APPRENDRE EN EXPLORANT
                    </div>
                    <h1 style={{ margin: '0.35rem 0 0.25rem', fontSize: '1.75rem' }}>Connexion</h1>
                    <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.92rem' }}>
                        Entrez dans Mystery City ou découvrez la plateforme en visiteur.
                    </p>
                </div>

                <a
                    href={GOOGLE_AUTH_URL}
                    style={{
                        width: '100%',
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
                            <Mail size={15} /> Pseudo ou adresse e-mail
                        </span>
                        <input
                            className="mc-input"
                            type="text"
                            required
                            value={identifier}
                            onChange={(e) => setIdentifier(e.target.value)}
                            placeholder="ex. manar_douae"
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
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                            placeholder="••••••••"
                        />
                    </label>

                    <button type="submit" className="mc-btn" disabled={loading} style={{ marginTop: '0.25rem' }}>
                        {loading ? 'Connexion...' : 'Se connecter'}
                    </button>
                </form>

                <button
                    type="button"
                    onClick={handleGuest}
                    className="mc-btn-secondary"
                    style={{
                        width: '100%',
                        marginTop: '0.85rem',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        gap: 8,
                    }}
                >
                    <Eye size={16} /> Continuer en tant que visiteur
                </button>

                <p style={{ textAlign: 'center', margin: '1.15rem 0 0', color: '#94a3b8', fontSize: '0.9rem' }}>
                    Pas encore de compte ?{' '}
                    <Link to="/register" style={{ color: '#f5c542', fontWeight: 700 }}>
                        S&apos;inscrire
                    </Link>
                </p>
            </div>
        </div>
    );
}