import { useEffect, useState, type SyntheticEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, LogOut, Save, Settings, Shield, User } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

export function SettingsPage() {
    const { user, refreshUser, logout } = useAuth();
    const navigate = useNavigate();

    const initialPseudo = user?.pseudo || user?.username || '';
    const [pseudo, setPseudo] = useState(initialPseudo);
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        setPseudo(user?.pseudo || user?.username || '');
    }, [user]);

    const handleSaveProfile = async (e: SyntheticEvent<HTMLFormElement>) => {
        e.preventDefault();
        const trimmed = pseudo.trim();
        if (!trimmed) {
            toast.error('Veuillez saisir un pseudo valide.');
            return;
        }

        setSaving(true);
        try {
            await apiFetch('/auth/profile', {
                method: 'PUT',
                body: JSON.stringify({ pseudo: trimmed, username: trimmed }),
            }).catch(async () => {
                await apiFetch('/users/me', {
                    method: 'PUT',
                    body: JSON.stringify({ pseudo: trimmed, username: trimmed }),
                });
            });

            await refreshUser();
            toast.success('Profil mis à jour !');
        } catch (err) {
            toast.error(
                err instanceof ApiError
                    ? err.message
                    : 'Impossible de mettre à jour le profil pour le moment.'
            );
        } finally {
            setSaving(false);
        }
    };

    const handleLogout = async () => {
        await logout();
        navigate('/login', { replace: true });
    };

    const roleLabel = user?.role || 'PLAYER';

    return (
        <div style={{ maxWidth: 820, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div style={{ marginBottom: '1.25rem' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>
            </div>

            <div className="mc-card" style={{ padding: '1.75rem', marginBottom: '1.5rem' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                    <Settings size={16} /> PARAMÈTRES DU COMPTE
                </div>
                <h1 style={{ margin: '0.3rem 0 0.25rem', fontSize: '1.75rem' }}>Votre Profil</h1>
                <p style={{ margin: 0, color: '#94a3b8' }}>
                    Consultez votre progression, modifiez votre pseudo et gérez votre session.
                </p>
            </div>

            <div className="mc-card" style={{ padding: '1.65rem', marginBottom: '1.5rem' }}>
                <div
                    style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
                        gap: '1rem',
                        marginBottom: '1.5rem',
                        padding: '1rem',
                        borderRadius: 12,
                        background: 'rgba(9, 13, 28, 0.65)',
                    }}
                >
                    <div>
                        <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Niveau actuel</div>
                        <strong style={{ fontSize: '1.2rem', color: '#f5c542' }}>
                            Niveau {user?.level ?? user?.niveau ?? 1}
                        </strong>
                    </div>
                    <div>
                        <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>XP total</div>
                        <strong style={{ fontSize: '1.2rem', color: '#22c55e' }}>
                            {user?.totalXp ?? user?.xp ?? 0} XP
                        </strong>
                    </div>
                    <div>
                        <div style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Rôle</div>
                        <strong style={{ fontSize: '1.05rem', display: 'inline-flex', alignItems: 'center', gap: 5 }}>
                            <Shield size={15} color="#f5c542" /> {roleLabel}
                        </strong>
                    </div>
                </div>

                <form onSubmit={handleSaveProfile} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                    <div>
                        <label
                            htmlFor="settings-pseudo"
                            style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 6, fontSize: '0.9rem' }}
                        >
                            <User size={15} color="#f5c542" /> Pseudo affiché
                        </label>
                        <input
                            id="settings-pseudo"
                            className="mc-input"
                            type="text"
                            value={pseudo}
                            onChange={(e) => setPseudo(e.target.value)}
                            placeholder="Votre pseudo"
                        />
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.85rem', marginTop: '0.5rem' }}>
                        <button
                            type="submit"
                            className="mc-btn"
                            disabled={saving}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 7 }}
                        >
                            <Save size={16} /> {saving ? 'Enregistrement...' : 'Enregistrer le profil'}
                        </button>

                        <button
                            type="button"
                            className="mc-btn-secondary"
                            onClick={handleLogout}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 7, color: '#fca5a5' }}
                        >
                            <LogOut size={16} /> Se déconnecter
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
}