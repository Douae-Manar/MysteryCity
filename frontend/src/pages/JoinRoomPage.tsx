import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { DoorOpen, Loader2 } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';

interface JoinRoomResponse {
    code?: string;
    roomCode?: string;
    gameType?: string;
}

export function JoinRoomPage() {
    const { code } = useParams<{ code: string }>();
    const navigate = useNavigate();
    const [statusMsg, setStatusMsg] = useState('Connexion à la room en cours...');
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        const cleanCode = (code || '').trim();
        if (!cleanCode) {
            setFailed(true);
            setStatusMsg('Code d’invitation invalide.');
            return;
        }

        let cancelled = false;

        apiFetch<JoinRoomResponse>('/rooms/join', {
            method: 'POST',
            body: JSON.stringify({ code: cleanCode, roomCode: cleanCode }),
        })
            .then((res) => {
                if (cancelled) return;
                toast.success(`Vous avez rejoint la room ${cleanCode} !`);
                const gType = (res?.gameType || 'TRAITOR').toUpperCase();
                navigate(`/multi/${gType}`, {
                    replace: true,
                    state: { joinedRoom: res, code: cleanCode },
                });
            })
            .catch((err) => {
                if (cancelled) return;
                setFailed(true);
                setStatusMsg(
                    err instanceof ApiError
                        ? err.message
                        : 'Impossible de rejoindre cette room pour le moment.'
                );
            });

        return () => {
            cancelled = true;
        };
    }, [code, navigate]);

    return (
        <div style={{ maxWidth: 520, margin: '3.5rem auto', padding: '0 1.25rem' }}>
            <div className="mc-card" style={{ padding: '2rem', textAlign: 'center' }}>
                <DoorOpen size={38} color="#f5c542" style={{ margin: '0 auto 0.85rem' }} />
                <h2 style={{ margin: '0 0 0.5rem' }}>Invitation à une Room</h2>
                {code && (
                    <p style={{ color: '#f5c542', fontWeight: 700, letterSpacing: 1, margin: '0 0 1rem' }}>
                        Code : {code}
                    </p>
                )}

                <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: failed ? '#fca5a5' : '#cbd5e1' }}>
                    {!failed && <Loader2 size={18} style={{ animation: 'spin 1s linear infinite' }} />}
                    <span>{statusMsg}</span>
                </div>

                {failed && (
                    <div style={{ marginTop: '1.5rem' }}>
                        <Link to="/city" className="mc-btn">
                            Retourner à la ville
                        </Link>
                    </div>
                )}
            </div>
        </div>
    );
}