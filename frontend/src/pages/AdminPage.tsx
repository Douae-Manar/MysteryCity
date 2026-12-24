import { useEffect, useState } from 'react';
import { Navigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Shield, RefreshCw, Users, Layers, Sparkles } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface AdminStats {
    usersCount?: number;
    challengesCount?: number;
    questionsCount?: number;
    attemptsCount?: number;
}

export function AdminPage() {
    const { isAdmin, loading: authLoading } = useAuth();
    const [stats, setStats] = useState<AdminStats | null>(null);
    const [loading, setLoading] = useState(false);

    const loadStats = async () => {
        setLoading(true);
        try {
            const data = await apiFetch<AdminStats>('/admin/stats');
            setStats(data ?? {});
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement admin impossible');
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        if (isAdmin) {
            loadStats();
        }
    }, [isAdmin]);

    if (authLoading) return null;
    if (!isAdmin) return <Navigate to="/city" replace />;

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.88), rgba(6, 10, 24, 0.96)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '2rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 1120, margin: '0 auto' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, flexWrap: 'wrap', marginBottom: '1.5rem' }}>
                    <div>
                        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 700, fontSize: '0.85rem' }}>
                            <Shield size={16} /> ADMINISTRATION · ACCÈS RESTREINT
                        </div>
                        <h1 style={{ margin: '0.3rem 0 0', fontSize: '1.9rem' }}>Panneau Admin Mystery City</h1>
                    </div>
                    <button type="button" className="mc-btn-secondary" onClick={loadStats} disabled={loading} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <RefreshCw size={15} /> {loading ? 'Actualisation...' : 'Actualiser'}
                    </button>
                </div>

                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '1.1rem', marginBottom: '1.5rem' }}>
                    <div className="mc-card" style={{ padding: '1.25rem' }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#94a3b8', fontSize: '0.85rem' }}>
                            <Users size={16} color="#38bdf8" /> Utilisateurs
                        </div>
                        <div style={{ fontSize: '1.8rem', fontWeight: 800, color: '#f8fafc', marginTop: 6 }}>
                            {stats?.usersCount ?? '—'}
                        </div>
                    </div>
                    <div className="mc-card" style={{ padding: '1.25rem' }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#94a3b8', fontSize: '0.85rem' }}>
                            <Layers size={16} color="#f5c542" /> Défis actifs
                        </div>
                        <div style={{ fontSize: '1.8rem', fontWeight: 800, color: '#f8fafc', marginTop: 6 }}>
                            {stats?.challengesCount ?? '—'}
                        </div>
                    </div>
                    <div className="mc-card" style={{ padding: '1.25rem' }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#94a3b8', fontSize: '0.85rem' }}>
                            <Sparkles size={16} color="#22c55e" /> Questions BDD
                        </div>
                        <div style={{ fontSize: '1.8rem', fontWeight: 800, color: '#f8fafc', marginTop: 6 }}>
                            {stats?.questionsCount ?? '—'}
                        </div>
                    </div>
                </div>
            </div>
        </div>
    );
}