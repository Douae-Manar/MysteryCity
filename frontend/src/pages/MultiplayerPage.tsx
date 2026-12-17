import { useEffect, useState, type SyntheticEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import {
    ArrowLeft,
    Bot,
    Copy,
    KeyRound,
    MessageSquare,
    Send,
    ShieldAlert,
    Users,
} from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import * as wsModule from '../api/wsClient';
import { useAuth } from '../context/AuthContext';

interface RoomPlayer {
    id?: string | number;
    pseudo?: string;
    username?: string;
    isAi?: boolean;
    role?: string;
}

interface RoomState {
    code?: string;
    roomCode?: string;
    gameType?: string;
    status?: string;
    players?: RoomPlayer[];
    privateClue?: string;
    clue?: string;
    puzzlePrompt?: string;
}

interface ChatMessage {
    id: string;
    sender: string;
    text: string;
}

function resolveWsClient(): any {
    const mod = wsModule as any;
    if (typeof mod.getWsClient === 'function') return mod.getWsClient();
    if (mod.wsClient) return mod.wsClient;
    if (mod.default) {
        return typeof mod.default === 'function' ? mod.default() : mod.default;
    }
    return null;
}

export function MultiplayerPage() {
    const { gameType: rawGameType } = useParams<{ gameType: string }>();
    const { user } = useAuth();
    const gameType = (rawGameType || 'TRAITOR').toUpperCase();
    const isEscape = gameType.includes('ESCAPE');

    const [modeChoice, setModeChoice] = useState<'FRIENDS' | 'AI'>('FRIENDS');
    const [room, setRoom] = useState<RoomState | null>(null);
    const [creating, setCreating] = useState(false);
    const [messages, setMessages] = useState<ChatMessage[]>([]);
    const [chatInput, setChatInput] = useState('');
    const [puzzleAnswer, setPuzzleAnswer] = useState('');
    const [voteTarget, setVoteTarget] = useState('');

    const activeCode = room?.code || room?.roomCode || '';

    useEffect(() => {
        const ws = resolveWsClient();
        if (!ws || typeof ws.on !== 'function') return;

        const handleEvent = (payload: any) => {
            if (payload?.players) {
                setRoom((prev) => (prev ? { ...prev, players: payload.players } : prev));
            }
            if (payload?.message || payload?.text) {
                setMessages((prev) => [
                    ...prev,
                    {
                        id: `${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
                        sender: payload.sender || payload.pseudo || 'Système',
                        text: payload.message || payload.text,
                    },
                ]);
            }
            if (payload?.privateClue || payload?.clue) {
                setRoom((prev) =>
                    prev
                        ? { ...prev, privateClue: payload.privateClue || payload.clue }
                        : prev
                );
            }
        };

        ws.on('room', handleEvent);
        ws.on('chat', handleEvent);
        ws.on('message', handleEvent);

        return () => {
            if (typeof ws.off === 'function') {
                ws.off('room', handleEvent);
                ws.off('chat', handleEvent);
                ws.off('message', handleEvent);
            }
        };
    }, []);

    const createRoom = async (targetMode: 'FRIENDS' | 'AI') => {
        setModeChoice(targetMode);
        setCreating(true);
        setMessages([]);

        try {
            const endpoint = targetMode === 'AI' ? '/rooms/create-ai' : '/rooms/create';
            const data = await apiFetch<RoomState>(endpoint, {
                method: 'POST',
                body: JSON.stringify({
                    gameType,
                    mode: targetMode,
                    aiMode: targetMode === 'AI',
                }),
            });
            setRoom(data ?? {});
            toast.success(
                targetMode === 'AI'
                    ? 'Partie contre l’IA créée !'
                    : 'Room créée ! Partagez le lien d’invitation.'
            );
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de créer la room.');
        } finally {
            setCreating(false);
        }
    };

    const copyInviteLink = () => {
        if (!activeCode) return;
        const url = `${window.location.origin}/join/${activeCode}`;
        navigator.clipboard?.writeText(url).then(
            () => toast.success('Lien d’invitation copié !'),
            () => toast.info(`Code de la room : ${activeCode}`)
        );
    };

    const handleSendChat = async (e: SyntheticEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (!chatInput.trim()) return;

        const senderName = user?.pseudo || user?.username || 'Joueur';
        const textToSend = chatInput.trim();
        setChatInput('');

        setMessages((prev) => [
            ...prev,
            { id: `${Date.now()}-${Math.random().toString(36).slice(2, 6)}`, sender: senderName, text: textToSend },
        ]);

        const ws = resolveWsClient();
        if (ws && typeof ws.send === 'function') {
            ws.send({ type: 'chat', roomCode: activeCode, sender: senderName, message: textToSend });
        } else if (activeCode) {
            apiFetch(`/rooms/${activeCode}/chat`, {
                method: 'POST',
                body: JSON.stringify({ message: textToSend }),
            }).catch(() => {});
        }
    };

    const handleActionSubmit = async (e: SyntheticEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (!activeCode) return;

        if (isEscape) {
            if (!puzzleAnswer.trim()) return;
            try {
                await apiFetch(`/rooms/${activeCode}/action`, {
                    method: 'POST',
                    body: JSON.stringify({ action: 'SOLVE_PUZZLE', answer: puzzleAnswer.trim() }),
                });
                toast.success('Proposition envoyée !');
                setPuzzleAnswer('');
            } catch (err) {
                toast.error(err instanceof ApiError ? err.message : 'Action impossible.');
            }
        } else {
            if (!voteTarget.trim()) return;
            try {
                await apiFetch(`/rooms/${activeCode}/action`, {
                    method: 'POST',
                    body: JSON.stringify({ action: 'VOTE', target: voteTarget.trim() }),
                });
                toast.success(`Vote enregistré contre ${voteTarget.trim()}`);
            } catch (err) {
                toast.error(err instanceof ApiError ? err.message : 'Vote impossible.');
            }
        }
    };

    const bannerImage = isEscape
        ? '/images/08_fond_escape_room.png'
        : '/images/03_carte_ville_sans_etiquettes.png';

    return (
        <div style={{ maxWidth: 1020, margin: '0 auto', padding: '2rem 1.25rem' }}>
            <div style={{ marginBottom: '1.25rem' }}>
                <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542' }}>
                    <ArrowLeft size={16} /> Retour à la ville
                </Link>
            </div>

            <div
                className="mc-card"
                style={{
                    overflow: 'hidden',
                    marginBottom: '1.5rem',
                    position: 'relative',
                    minHeight: 155,
                    display: 'flex',
                    alignItems: 'flex-end',
                }}
            >
                <img
                    src={bannerImage}
                    alt={isEscape ? 'Escape Room' : 'Le Traître'}
                    style={{
                        position: 'absolute',
                        inset: 0,
                        width: '100%',
                        height: '100%',
                        objectFit: 'cover',
                        opacity: 0.42,
                    }}
                />
                <div
                    style={{
                        position: 'relative',
                        padding: '1.4rem',
                        width: '100%',
                        background: 'linear-gradient(transparent, rgba(7,11,25,0.92))',
                    }}
                >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#f5c542', fontSize: '0.85rem', fontWeight: 700 }}>
                        {isEscape ? <KeyRound size={16} /> : <ShieldAlert size={16} />}
                        {isEscape ? 'NIVEAU 3 · ESCAPE ROOM (3–5 JOUEURS)' : 'NIVEAU 2 · LE TRAÎTRE (6–10 JOUEURS)'}
                    </div>
                    <h1 style={{ margin: '0.25rem 0 0', fontSize: '1.75rem' }}>
                        {isEscape ? 'Escape Room Coopérative' : 'Le Traître'}
                    </h1>
                </div>
            </div>

            <div className="mc-card" style={{ padding: '1.5rem', marginBottom: '1.5rem' }}>
                <h3 style={{ marginTop: 0 }}>Choisissez votre mode de jeu</h3>
                <div style={{ display: 'flex', gap: '0.85rem', flexWrap: 'wrap' }}>
                    <button
                        type="button"
                        className={modeChoice === 'FRIENDS' ? 'mc-btn' : 'mc-btn-secondary'}
                        disabled={creating}
                        onClick={() => createRoom('FRIENDS')}
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
                    >
                        <Users size={17} /> Jouer avec des amis
                    </button>

                    <button
                        type="button"
                        className={modeChoice === 'AI' ? 'mc-btn' : 'mc-btn-secondary'}
                        disabled={creating}
                        onClick={() => createRoom('AI')}
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
                    >
                        <Bot size={17} /> Jouer contre l&apos;IA
                    </button>
                </div>

                {activeCode && (
                    <div
                        style={{
                            marginTop: '1.25rem',
                            padding: '0.95rem 1.1rem',
                            borderRadius: 12,
                            background: 'rgba(9, 13, 28, 0.75)',
                            border: '1px solid rgba(245, 197, 66, 0.35)',
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'center',
                            flexWrap: 'wrap',
                            gap: '0.75rem',
                        }}
                    >
                        <div>
                            <div style={{ fontSize: '0.82rem', color: '#94a3b8' }}>Code de la room</div>
                            <strong style={{ fontSize: '1.2rem', color: '#f5c542', letterSpacing: 1 }}>{activeCode}</strong>
                        </div>

                        <button
                            type="button"
                            className="mc-btn-secondary"
                            onClick={copyInviteLink}
                            style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                        >
                            <Copy size={15} /> Copier le lien d&apos;invitation
                        </button>
                    </div>
                )}
            </div>

            {room && (
                <div
                    style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))',
                        gap: '1.35rem',
                    }}
                >
                    <div className="mc-card" style={{ padding: '1.5rem' }}>
                        <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
                            <Users size={18} color="#f5c542" /> Joueurs &amp; Indices
                        </h3>

                        {(room.privateClue || room.clue) && (
                            <div
                                style={{
                                    padding: '0.8rem',
                                    borderRadius: 10,
                                    background: 'rgba(245, 197, 66, 0.12)',
                                    border: '1px solid rgba(245, 197, 66, 0.35)',
                                    marginBottom: '1rem',
                                    fontSize: '0.9rem',
                                    color: '#fde68a',
                                }}
                            >
                                <strong>Indice privé :</strong> {room.privateClue || room.clue}
                            </div>
                        )}

                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', marginBottom: '1.25rem' }}>
                            {(room.players && room.players.length > 0
                                    ? room.players
                                    : [{ pseudo: user?.pseudo || user?.username || 'Vous', role: isEscape ? 'Explorateur' : 'Enquêteur' }]
                            ).map((p, i) => (
                                <div
                                    key={p.id ?? i}
                                    style={{
                                        padding: '0.6rem 0.85rem',
                                        borderRadius: 9,
                                        background: 'rgba(9, 13, 28, 0.65)',
                                        display: 'flex',
                                        justifyContent: 'space-between',
                                        fontSize: '0.9rem',
                                    }}
                                >
                                    <span>{p.pseudo || p.username || `Joueur ${i + 1}`}</span>
                                    <span style={{ color: '#94a3b8' }}>
                    {p.isAi ? 'IA' : p.role || 'Actif'}
                  </span>
                                </div>
                            ))}
                        </div>

                        <form onSubmit={handleActionSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                            {isEscape ? (
                                <>
                                    <label style={{ fontSize: '0.88rem', color: '#cbd5e1' }}>
                                        {room.puzzlePrompt || 'Soumettre un code ou une réponse d’énigme'}
                                    </label>
                                    <input
                                        className="mc-input"
                                        type="text"
                                        value={puzzleAnswer}
                                        onChange={(e) => setPuzzleAnswer(e.target.value)}
                                        placeholder="Ex. 427 ou LUMIERE"
                                    />
                                    <button type="submit" className="mc-btn">Valider l&apos;énigme</button>
                                </>
                            ) : (
                                <>
                                    <label style={{ fontSize: '0.88rem', color: '#cbd5e1' }}>
                                        Voter contre un joueur suspect
                                    </label>
                                    <input
                                        className="mc-input"
                                        type="text"
                                        value={voteTarget}
                                        onChange={(e) => setVoteTarget(e.target.value)}
                                        placeholder="Pseudo du joueur à exclure"
                                    />
                                    <button type="submit" className="mc-btn">Envoyer mon vote</button>
                                </>
                            )}
                        </form>
                    </div>

                    <div className="mc-card" style={{ padding: '1.5rem', display: 'flex', flexDirection: 'column' }}>
                        <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
                            <MessageSquare size={18} color="#f5c542" /> Discussion de la room
                        </h3>

                        <div
                            style={{
                                flex: 1,
                                minHeight: 200,
                                maxHeight: 280,
                                overflowY: 'auto',
                                padding: '0.75rem',
                                borderRadius: 10,
                                background: 'rgba(9, 13, 28, 0.65)',
                                marginBottom: '0.85rem',
                                display: 'flex',
                                flexDirection: 'column',
                                gap: '0.5rem',
                            }}
                        >
                            {messages.length === 0 ? (
                                <p style={{ color: '#94a3b8', margin: 0, fontSize: '0.88rem' }}>
                                    Aucun message pour l&apos;instant. Échangez vos indices ici.
                                </p>
                            ) : (
                                messages.map((m) => (
                                    <div key={m.id} style={{ fontSize: '0.9rem' }}>
                                        <strong style={{ color: '#f5c542' }}>{m.sender} :</strong>{' '}
                                        <span style={{ color: '#e2e8f0' }}>{m.text}</span>
                                    </div>
                                ))
                            )}
                        </div>

                        <form onSubmit={handleSendChat} style={{ display: 'flex', gap: '0.5rem' }}>
                            <input
                                className="mc-input"
                                type="text"
                                value={chatInput}
                                onChange={(e) => setChatInput(e.target.value)}
                                placeholder="Écrire un message..."
                            />
                            <button type="submit" className="mc-btn" style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                                <Send size={15} /> Envoyer
                            </button>
                        </form>
                    </div>
                </div>
            )}
        </div>
    );
}