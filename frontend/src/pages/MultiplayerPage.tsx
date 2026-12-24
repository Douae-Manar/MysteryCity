import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Eye, Lock, ShieldAlert, Users, KeyRound, Send } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface RoomState {
    code?: string;
    gameType?: string;
    status?: string;
    players?: Array<{ username?: string; alive?: boolean; score?: number }>;
    currentEnigma?: {
        title?: string;
        description?: string;
        clueText?: string;
    };
    messages?: Array<{ sender?: string; text?: string }>;
}

const AVATAR_MAP: Record<string, { label: string; src: string }> = {
    avatar_01: { label: 'Aventurier', src: '/avatar_01.png' },
    avatar_02: { label: 'Explorateur', src: '/avatar_02.png' },
    avatar_03: { label: 'Érudite', src: '/avatar_03.png' },
    avatar_04: { label: 'Détective', src: '/avatar_04.png' },
    avatar_05: { label: 'Scientifique', src: '/avatar_05.png' },
    avatar_06: { label: 'Stratège', src: '/avatar_06.png' },
};

export function MultiplayerPage() {
    const { gameType = 'ESCAPE_ROOM' } = useParams();
    const { isGuest } = useAuth();
    const navigate = useNavigate();

    const isEscape = gameType.toUpperCase() === 'ESCAPE_ROOM';
    const bgImage = isEscape ? '/08_fond_escape_room.png' : '/01_ville_fantasy_vue_generale.png';

    const [roomCode, setRoomCode] = useState(() => localStorage.getItem('mc_room_code') || '');
    const [room, setRoom] = useState<RoomState | null>(null);
    const [answer, setAnswer] = useState('');
    const [chatText, setChatText] = useState('');
    const [loading, setLoading] = useState(false);

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    const createRoom = async () => {
        if (isGuest) return;
        setLoading(true);
        try {
            const data = await apiFetch<RoomState>('/rooms/create', {
                method: 'POST',
                body: JSON.stringify({ gameType: gameType.toUpperCase() }),
            });
            const code = data?.code || '';
            setRoomCode(code);
            localStorage.setItem('mc_room_code', code);
            setRoom(data);
            toast.success(`Salon créé : ${code}`);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Création impossible');
        } finally {
            setLoading(false);
        }
    };

    const fetchRoom = async (code: string) => {
        if (!code || isGuest) return;
        try {
            const data = await apiFetch<RoomState>(`/rooms/${encodeURIComponent(code)}`);
            setRoom(data);
        } catch {
            // ignore
        }
    };

    useEffect(() => {
        if (!isGuest && roomCode) {
            fetchRoom(roomCode);
            const t = window.setInterval(() => fetchRoom(roomCode), 4000);
            return () => window.clearInterval(t);
        }
    }, [isGuest, roomCode]);

    const sendAction = async (endpoint: string, payload: Record<string, unknown>) => {
        if (!roomCode || isGuest) return;
        try {
            const data = await apiFetch<RoomState>(`/rooms/${encodeURIComponent(roomCode)}/${endpoint}`, {
                method: 'POST',
                body: JSON.stringify(payload),
            });
            setRoom(data);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Action refusée');
        }
    };

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(7, 10, 22, 0.75), rgba(7, 10, 22, 0.92)), url('${bgImage}')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 1020, margin: '0 auto' }}>
                <div style={{ marginBottom: '1rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 10 }}>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700, background: 'rgba(7,11,25,0.85)', padding: '0.35rem 0.8rem', borderRadius: 999, border: '1px solid rgba(245,197,66,0.4)' }}>
                        {isEscape ? <KeyRound size={15} /> : <ShieldAlert size={15} />}
                        {isEscape ? 'ESCAPE ROOM · NIVEAU 3' : 'PLACE DU TRAÎTRE · NIVEAU 2'}
                    </div>
                </div>

                {isGuest ? (
                    <div className="mc-card" style={{ padding: '2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
                        <Eye size={36} color="#38bdf8" style={{ margin: '0 auto 0.65rem' }} />
                        <h2 style={{ margin: '0 0 0.4rem' }}>Aperçu Visiteur — Multijoueur</h2>
                        <p style={{ margin: '0 0 1.25rem', color: '#cbd5e1' }}>
                            Connectez-vous pour créer ou rejoindre un salon multijoueur.
                        </p>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            <Lock size={15} style={{ marginRight: 6, verticalAlign: 'middle' }} /> Se connecter pour jouer
                        </button>
                    </div>
                ) : (
                    <>
                        <div className="mc-card" style={{ padding: '1.35rem', marginBottom: '1.25rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12, background: 'rgba(9,14,30,0.92)' }}>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                                <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 58, height: 58, borderRadius: '50%', objectFit: 'cover', border: '2px solid #f5c542' }} />
                                <div>
                                    <h1 style={{ margin: 0, fontSize: '1.45rem' }}>
                                        {isEscape ? 'Escape Room Coopératif' : 'Place du Traître'}
                                    </h1>
                                    <div style={{ color: '#94a3b8', fontSize: '0.88rem' }}>
                                        Code salon : <strong style={{ color: '#f5c542' }}>{roomCode || 'Aucun'}</strong>
                                    </div>
                                </div>
                            </div>

                            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                                <button type="button" className="mc-btn" onClick={createRoom} disabled={loading}>
                                    {loading ? 'Création...' : 'Créer un salon'}
                                </button>
                                <Link to="/join" className="mc-btn-secondary">
                                    Rejoindre un code
                                </Link>
                            </div>
                        </div>

                        {room && (
                            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))', gap: '1.15rem' }}>
                                <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)' }}>
                                    <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
                                        <Users size={18} color="#f5c542" /> Joueurs ({room.players?.length ?? 0})
                                    </h3>
                                    <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                                        {(room.players ?? []).map((p, i) => (
                                            <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '0.5rem 0.75rem', borderRadius: 10, background: 'rgba(15,23,42,0.85)' }}>
                                                <span>{p.username}</span>
                                                <span style={{ color: '#f5c542', fontWeight: 700 }}>{p.score ?? 0} pts</span>
                                            </div>
                                        ))}
                                    </div>
                                </div>

                                <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)' }}>
                                    <h3 style={{ marginTop: 0 }}>{room.currentEnigma?.title || 'Défi en cours'}</h3>
                                    <p style={{ color: '#cbd5e1' }}>{room.currentEnigma?.description || 'En attente des joueurs...'}</p>
                                    {room.currentEnigma?.clueText && (
                                        <div style={{ color: '#f5c542', fontSize: '0.88rem', marginBottom: '0.85rem' }}>
                                            Indice : {room.currentEnigma.clueText}
                                        </div>
                                    )}
                                    <div style={{ display: 'flex', gap: 8 }}>
                                        <input
                                            className="mc-input"
                                            value={answer}
                                            onChange={(e) => setAnswer(e.target.value)}
                                            placeholder="Votre réponse / vote..."
                                        />
                                        <button
                                            type="button"
                                            className="mc-btn"
                                            onClick={() => {
                                                sendAction('action', { answer: answer.trim() });
                                                setAnswer('');
                                            }}
                                        >
                                            Valider
                                        </button>
                                    </div>
                                </div>

                                <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)', gridColumn: '1 / -1' }}>
                                    <h3 style={{ marginTop: 0 }}>Communication d&apos;équipe</h3>
                                    <div style={{ maxHeight: 170, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6, marginBottom: '0.85rem' }}>
                                        {(room.messages ?? []).map((m, i) => (
                                            <div key={i} style={{ fontSize: '0.9rem', color: '#e2e8f0' }}>
                                                <strong style={{ color: '#f5c542' }}>{m.sender} :</strong> {m.text}
                                            </div>
                                        ))}
                                    </div>
                                    <div style={{ display: 'flex', gap: 8 }}>
                                        <input
                                            className="mc-input"
                                            value={chatText}
                                            onChange={(e) => setChatText(e.target.value)}
                                            placeholder="Partager un indice..."
                                        />
                                        <button
                                            type="button"
                                            className="mc-btn-secondary"
                                            onClick={() => {
                                                if (!chatText.trim()) return;
                                                sendAction('chat', { text: chatText.trim() });
                                                setChatText('');
                                            }}
                                        >
                                            <Send size={16} />
                                        </button>
                                    </div>
                                </div>
                            </div>
                        )}
                    </>
                )}
            </div>
        </div>
    );
}