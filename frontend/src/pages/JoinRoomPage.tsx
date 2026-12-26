import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Eye, KeyRound, Lock } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

export function JoinRoomPage() {
    const { isGuest } = useAuth();
    const navigate = useNavigate();
    // /join/:code — le code peut venir du lien du salon
    const { code: codeParam } = useParams();
    const [code, setCode] = useState(() => (codeParam ?? '').toUpperCase());
    const [loading, setLoading] = useState(false);

    // Arrivée via /join/CODE → tentative de join automatique
    useEffect(() => {
        if (codeParam && !isGuest) {
            void handleJoin(new Event('submit') as unknown as FormEvent);
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [codeParam, isGuest]);

    const handleJoin = async (e: FormEvent) => {
        e.preventDefault();
        if (isGuest) return;
        const clean = code.trim().toUpperCase();
        if (!clean) return;
        setLoading(true);
        try {
            const res = await apiFetch<{ game?: string; gameType?: string; sessionCode?: string; code?: string }>(`/rooms/${encodeURIComponent(clean)}/join`, {
                method: 'POST',
            });
            const game = (res?.game || res?.gameType || 'ESCAPE_ROOM').toUpperCase();
            localStorage.setItem('mc_room_code', clean);
            localStorage.setItem('mc_room_game', game);
            toast.success(`Salon ${clean} rejoint`);
            // L'API renvoie "game" (pas "gameType") — sinon on tombait
            // toujours sur /multi/ESCAPE_ROOM même pour une salle Traître.
            navigate(`/multi/${game}`);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Code invalide');
        } finally {
            setLoading(false);
        }
    };

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(7, 10, 22, 0.78), rgba(7, 10, 22, 0.94)), url('/08_fond_escape_room.png')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                padding: '2rem 1rem',
            }}
        >
            <div className="mc-card" style={{ width: '100%', maxWidth: 440, padding: '2rem', background: 'rgba(9,14,30,0.92)' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600, marginBottom: '1rem' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>

                {isGuest ? (
                    <div style={{ textAlign: 'center' }}>
                        <Eye size={34} color="#38bdf8" style={{ margin: '0 auto 0.6rem' }} />
                        <h1 style={{ margin: '0 0 0.4rem', fontSize: '1.5rem' }}>Aperçu Visiteur</h1>
                        <p style={{ color: '#cbd5e1', margin: '0 0 1.25rem' }}>
                            Connectez-vous pour rejoindre un salon multijoueur.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter
                        </button>
                    </div>
                ) : (
                    <form onSubmit={handleJoin} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#f5c542', fontWeight: 700 }}>
                            <KeyRound size={18} /> Rejoindre un salon
                        </div>
                        <input
                            className="mc-input"
                            value={code}
                            onChange={(e) => setCode(e.target.value.toUpperCase())}
                            placeholder="Code du salon (ex. ABC123)"
                            required
                        />
                        <button type="submit" className="mc-btn" disabled={loading}>
                            {loading ? 'Connexion...' : 'Entrer dans le salon'}
                        </button>
                    </form>
                )}
            </div>
        </div>
    );
}