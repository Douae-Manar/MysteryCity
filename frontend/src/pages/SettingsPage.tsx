import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Save, Settings } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

export function SettingsPage() {
    const { user, refreshUser } = useAuth();
    const [username, setUsername] = useState(user?.username || '');
    const [lightMode, setLightMode] = useState(Boolean(user?.lightMode));
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        if (user) {
            setUsername(user.username || '');
            setLightMode(Boolean(user.lightMode));
        }
        if (!user || user.guest) return;
        let cancelled = false;
        apiFetch<{ lightMode?: boolean }>('/settings')
            .then((res) => {
                if (!cancelled && typeof res?.lightMode === 'boolean') {
                    setLightMode(res.lightMode);
                }
            })
            .catch(() => {});
        return () => {
            cancelled = true;
        };
    }, [user]);

    const handleSave = async (e: FormEvent) => {
        e.preventDefault();
        setSaving(true);
        try {
            await apiFetch('/me', {
                method: 'PUT',
                body: JSON.stringify({
                    username: username.trim(),
                    lightMode,
                }),
            });
            await refreshUser();
            toast.success('Paramètres enregistrés');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Sauvegarde impossible');
        } finally {
            setSaving(false);
        }
    };

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.84), rgba(6, 10, 24, 0.94)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 640, margin: '0 auto' }}>
                <div style={{ marginBottom: '1.25rem' }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                </div>

                <form onSubmit={handleSave} className="mc-card" style={{ padding: '1.75rem', background: 'rgba(9, 14, 30, 0.92)', display: 'flex', flexDirection: 'column', gap: '1.1rem' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                        <Settings size={24} color="#f5c542" />
                        <h1 style={{ margin: 0, fontSize: '1.6rem' }}>Paramètres</h1>
                    </div>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                        <span style={{ color: '#cbd5e1', fontSize: '0.9rem' }}>Pseudo</span>
                        <input
                            className="mc-input"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            required
                        />
                    </label>

                    <label style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer', color: '#e2e8f0' }}>
                        <input
                            type="checkbox"
                            checked={lightMode}
                            onChange={(e) => setLightMode(e.target.checked)}
                        />
                        <span>Mode léger (désactiver la 3D par défaut sur la ville)</span>
                    </label>

                    <button type="submit" className="mc-btn" disabled={saving} style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}>
                        <Save size={16} /> {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                </form>
            </div>
        </div>
    );
}