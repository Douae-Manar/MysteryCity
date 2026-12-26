import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Eye, Lock, Mic, MicOff, PhoneOff, ShieldAlert, Star, Users, KeyRound, Send, Vote, Search, MessageSquare } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useCityStatus } from '../hooks/useCityStatus';
import { useVoiceChat } from '../hooks/useVoiceChat';
import { LockedZone } from '../components/LockedZone';
import { ReconnectingWebSocket } from '../api/wsClient';
import { useAuth } from '../context/AuthContext';

interface RoomPlayer {
    playerId?: number;
    userId?: number | string | null;
    pseudo?: string;
    username?: string;
    isBot?: boolean;
    isReady?: boolean;
    isHost?: boolean;
    status?: string;
    alive?: boolean;
    score?: number;
}

interface RoomPuzzle {
    puzzleId?: number;
    title?: string;
    description?: string;
    status?: string;
    order?: number;
    timeLimit?: number | null;
    attempts?: number;
    maxAttempts?: number;
    clues?: Array<{ clueId?: number; revealed?: boolean; clueText?: string | null }>;
}

interface RoomMessage {
    userId?: number | string;
    pseudo?: string;
    sender?: string;
    text?: string;
    time?: string;
}

interface RoomState {
    code?: string;
    sessionCode?: string;
    game?: string;
    gameType?: string;
    status?: string;
    maxPlayers?: number;
    fillWithBots?: boolean;
    currentRound?: number;
    currentPhase?: string | null;
    winnerSide?: string | null;
    gameResult?: string | null;
    sessionId?: number;
    departAutoDans?: number | null;
    phaseEndsAt?: string | null;
    players?: RoomPlayer[];
    messages?: RoomMessage[];
    puzzles?: RoomPuzzle[];
    traitresRestants?: number;
    traitorAllies?: Array<{ playerId?: number; name?: string }>;
}

const AVATAR_MAP: Record<string, { label: string; src: string }> = {
    avatar_01: { label: 'Aventurier', src: '/avatar_01.png' },
    avatar_02: { label: 'Explorateur', src: '/avatar_02.png' },
    avatar_03: { label: 'Érudite', src: '/avatar_03.png' },
    avatar_04: { label: 'Détective', src: '/avatar_04.png' },
    avatar_05: { label: 'Scientifique', src: '/avatar_05.png' },
    avatar_06: { label: 'Stratège', src: '/avatar_06.png' },
};

const PHASE_LABELS: Record<string, string> = {
    PLAYING: 'Début de jeu',
    INSTRUCTIONS: 'Instructions',
    ROLE_REVEAL: 'Révélation des rôles',
    INVESTIGATION: 'Discussion & Enquêtes',
    DEBATE: 'Discussion',
    VOTE: 'Vote',
    RESULT: 'Résultats',
    FINISHED: 'Terminé',
};

const ROLE_LABELS: Record<string, string> = {
    TRAITOR: 'Traître',
    DETECTIVE: 'Détective',
    INNOCENT: 'Innocent',
    MAFIA: 'Mafia',
    VILLAGER: 'Villageois',
};

export function MultiplayerPage() {
    const { gameType = 'ESCAPE_ROOM' } = useParams();
    const { user, isGuest } = useAuth();
    const navigate = useNavigate();

    const isEscape = gameType.toUpperCase() === 'ESCAPE_ROOM';
    const isTraitor = gameType.toUpperCase() === 'TRAITOR';
    const bgImage = isEscape ? '/08_fond_escape_room.png' : '/01_ville_fantasy_vue_generale.png';

    const [roomCode, setRoomCode] = useState(() => {
        const code = localStorage.getItem('mc_room_code') || '';
        const game = (localStorage.getItem('mc_room_game') || '').toUpperCase();
        // Code sauvegardé pour un AUTRE jeu (ex. salon Traître rouvert sur
        // la page Escape Room) : on ne s'y reconnecte pas — chaque jeu a
        // sa propre salle et son propre chat.
        if (code && game && game !== gameType.toUpperCase()) {
            localStorage.removeItem('mc_room_code');
            localStorage.removeItem('mc_room_game');
            return '';
        }
        return code;
    });
    const [roomCodeInput, setRoomCodeInput] = useState('');
    const [room, setRoom] = useState<RoomState | null>(null);
    const [myRole, setMyRole] = useState<string | null>(null);
    const [myMission, setMyMission] = useState<string | null>(null);
    const [myFragment, setMyFragment] = useState<any>(null);
    const [fragmentRevealed, setFragmentRevealed] = useState(false);
    const [answer, setAnswer] = useState('');
    const [chatText, setChatText] = useState('');
    const [chatOpen, setChatOpen] = useState(() => localStorage.getItem('mc_chat_open') !== '0'); // panneau latéral chat
    // Préférences sauvegardées dans /settings (localStorage)
    const [withBots, setWithBots] = useState(() => localStorage.getItem('mc_default_bots') !== '0');
    const [loading, setLoading] = useState(false);
    const [voteProgress, setVoteProgress] = useState<{ received: number; expected: number } | null>(null);
    const [voteResult, setVoteResult] = useState<any>(null);
    const [gameEnd, setGameEnd] = useState<any>(null);
    const [traitorAllies, setTraitorAllies] = useState<Array<{ playerId?: number; name?: string }>>([]);
    const [phaseDuration, setPhaseDuration] = useState<number | null>(null);
    const [autoStartDans, setAutoStartDans] = useState<number | null>(null);
    const wsRef = useRef<ReconnectingWebSocket | null>(null);
    useCityStatus(isTraitor ? 'TRAITOR' : 'ESCAPE_ROOM'); // statut ville (debug/verrou futur)

    const activeAvatar = useMemo(() => {
        const id = localStorage.getItem('mc_avatar_id') || 'avatar_01';
        return AVATAR_MAP[id] ?? AVATAR_MAP.avatar_01;
    }, []);

    const roomStatus = (room?.status || '').toUpperCase();
    const currentPhase = (room?.currentPhase || '').toUpperCase();
    const phaseEndsAt = room?.phaseEndsAt || null;
    const isLobby = roomStatus === 'LOBBY' || roomStatus === 'WAITING';
    const isRunning = roomStatus === 'RUNNING';

    // Filet de sécurité : si la partie est terminée alors que le message
    // game_ended a été manqué (reconnexion, refresh), on reconstruit
    // l'écran de fin depuis l'état REST — sinon ni Rejouer/Quitter ni
    // le formulaire d'avis ne s'affichent jamais.
    useEffect(() => {
        // Filet de sécurité : statut FINISHED (REST) OU phase FINISHED
        // (le moteur pose currentPhase=FINISHED en toute fin de partie)
        // — couvre le cas où le message game_ended WS est manqué.
        const partieFinie = roomStatus === 'FINISHED' || currentPhase === 'FINISHED';
        if (partieFinie && !gameEnd && room) {
            setGameEnd({
                sessionId: room.sessionId ?? 0,
                winnerSide: room.winnerSide,
                gameResult: room.gameResult,
                code: room.code,
            });
        }
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [roomStatus, currentPhase, room?.sessionId, room?.code]);

    // Compte à rebours du départ automatique : recalé sur la valeur
    // serveur à chaque /etat puis décrémenté chaque seconde côté client.
    useEffect(() => {
        setAutoStartDans(room?.departAutoDans ?? null);
    }, [room?.departAutoDans]);

    useEffect(() => {
        if (autoStartDans == null || autoStartDans <= 0) return;
        const t = setTimeout(() => setAutoStartDans((v) => (v == null ? null : Math.max(0, v - 1))), 1000);
        return () => clearTimeout(t);
    }, [autoStartDans]);

    // Lobby : rafraîchit l'état toutes les 5 s (joueurs qui rejoignent,
    // compte à rebours du départ automatique).
    useEffect(() => {
        if (!roomCode || !isLobby || isGuest) return;
        const t = setInterval(() => { void fetchRoom(roomCode); }, 5000);
        return () => clearInterval(t);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [roomCode, isLobby, isGuest]);
    const players = room?.players ?? [];
    const myUserId = user?.id;
    const isHost = players.some((p) => p.isHost === true);
    // Quota de joueurs requis pour démarrer (même règle que le backend)
    const minPlayers = isTraitor ? 6 : 3;
    const joueursActifs = players.filter((p) => p.status !== 'LEFT' && p.status !== 'REPLACED_BY_BOT').length;
    const avecIA = !!room?.fillWithBots;
    // Avec IA : lançable à tout moment (les bots complètent au départ) ;
    // sans IA : il faut le quota de joueurs humains.
    const peutDemarrer = avecIA || joueursActifs >= minPlayers;

    // Verrouillage multi désactivé (tests) : Traître et Escape Room sont
    // accessibles directement, sans condition de progression solo.
    const multiplayerLocked = false;

    const activePuzzle = useMemo(
        () => (room?.puzzles ?? []).find((p) => p.status === 'IN_PROGRESS') ?? null,
        [room?.puzzles]
    );

    const wsSend = (payload: Record<string, unknown>): boolean => {
        return wsRef.current?.send(payload) ?? false;
    };

// Chat vocal WebRTC : myUserId numérique requis (invités exclus)
    const myNumericId = typeof myUserId === 'number' ? myUserId : null;
    const voice = useVoiceChat(
        wsSend,
        myNumericId,
        !isGuest && myNumericId != null && !!roomCode,
        roomCode || null
    );

    // Si le bouton vocal ne marche pas, affiche pourquoi
    const voiceIssue = isGuest ? 'Invité : vocal désactivé' : myNumericId == null ? 'Erreur : userId invalide' : null;

    const fetchRoom = async (code: string) => {
        if (!code || isGuest) return;
        try {
            // /etat : état complet + énigmes Escape + filet de sécurité des minuteurs (TB-04)
            const data = await apiFetch<RoomState>(`/rooms/${encodeURIComponent(code)}/etat`);
            // /etat ne contient PAS l'historique chat (réservé à room_state
            // WebSocket) — on préserve les messages déjà affichés sinon
            // le chat s'efface à chaque phase ou événement.
            setRoom((prev) => ({
                ...data,
                messages: prev?.messages ?? data.messages ?? [],
            }));
            setAutoStartDans(data.departAutoDans ?? null);
        } catch {
            // ignore
        }
    };

    const handleWsMessage = (msg: any) => {
        if (!msg || typeof msg !== 'object') return;
        // Messages vocaux (voice_*) + resync room_state → consommés par le hook
        if (voice.handleMessage(msg)) return;
        switch (msg.type) {
            case 'room_state':
                // Fusion : l'historique serveur + les messages live pas
                // encore persistés (sinon ils disparaîtraient à chaque état)
                setRoom((prev) => {
                    if (!prev) return msg;
                    const hist: RoomMessage[] = Array.isArray(msg.messages) ? msg.messages : [];
                    const locaux = (prev.messages ?? []).filter(
                        (lm) => !hist.some((h) => h.pseudo === lm.pseudo && h.text === lm.text)
                    );
                    const next = { ...msg, messages: [...hist, ...locaux] };

                    // Notification des nouvelles exclusions
                    const players: RoomPlayer[] = Array.isArray(msg.players) ? msg.players : [];
                    const anciens = Array.isArray(prev.players) ? prev.players : [];
                    const nouveauxExclus = players
                        .filter((p) => p.status === 'EXCLUDED' && !anciens.some((a) => a.status === 'EXCLUDED' && (a.pseudo || a.username) === (p.pseudo || p.username)))
                        .map((p) => p.pseudo || p.username || 'Joueur');
                    nouveauxExclus.forEach((nom) => toast.error(`${nom} a été exclu du jeu !`));

                    return next;
                });
                // Alliés traîtres : renvoyés en privé dans room_state
                // (absent pour les innocents — on n'écrase pas alors)
                if (Array.isArray(msg.traitorAllies)) {
                    setTraitorAllies(msg.traitorAllies);
                }
                break;
            case 'chat':
            case 'spectator_chat':
                setRoom((prev) => {
                    if (!prev) return prev;
                    const messages = [...(prev.messages ?? []), msg];
                    return { ...prev, messages };
                });
                break;
            case 'role_assigned':
                setMyRole(msg.role ?? null);
                setTraitorAllies(Array.isArray(msg.allies) ? msg.allies : []);
                if (msg.role) {
                    toast.info(`Votre rôle : ${ROLE_LABELS[msg.role] ?? msg.role}`);
                }
                break;
            case 'secret_mission':
                // hasMission=false → traître : efface toute mission d'une partie précédente
                setMyMission(msg.hasMission === false ? null : (msg.text ?? null));
                setMyFragment(msg.hasMission === false ? null : (msg.task ?? null));
                setFragmentRevealed(!!(msg.task?.revealed));
                if (msg.text) {
                    toast.info('Mission secrète reçue — gardez-la pour vous !');
                }
                break;
            case 'carte_reveal':
                // Révélation publique de la carte commune — visible par tous
                setRoom((prev) => {
                    if (!prev) return prev;
                    const obj = msg.objet;
                    // Le pseudo NE DOIT PAS être « LE TRAÎTRE » : seul un
                    // innocent peut révéler sa carte (le traître n'en a
                    // pas) — l'étiquette fausse accusait le joueur.
                    const texte = obj
                        ? `${msg.pseudo} a révélé la carte : ${obj.emoji} ${obj.nom}`
                        : `${msg.pseudo} a révélé sa carte.`;
                    return {
                        ...prev,
                        messages: [...(prev.messages ?? []), { pseudo: '🃏 CARTE', text: texte }],
                    };
                });
                toast.info(
                    msg.exclu
                        ? `Carte de ${msg.pseudo} révélée à son exclusion !`
                        : `${msg.pseudo} a révélé la carte du Sceau`
                );
                break;
            case 'error':
                if (msg.code && msg.code !== 'message_inconnu') {
                    // Codes métier → messages explicites pour le joueur
                    const ERREURS_SALLE: Record<string, string> = {
                        exclu_ne_peut_pas_voter:
                            '🚫 Puisque tu es exclu, tu ne peux pas voter — tu restes spectateur : tu vois et tu peux parler dans le chat des exclus.',
                        no_mission_task:
                            'Tu n\'as pas de carte à révéler.',
                        invalid_phase:
                            'Cette action n\'est pas possible en ce moment.',
                        forbidden_action:
                            'Action impossible pour ton rôle actuel.',
                    };
                    toast.error(ERREURS_SALLE[msg.code] ?? `Salle : ${msg.code}`);
                }
                break;
            case 'game_started':
                setGameEnd(null);
                setVoteResult(null);
                setVoteProgress(null);
                setTraitorAllies([]);
                toast.success('La partie commence !');
                break;
            case 'game_ended':
                setGameEnd(msg);
                // Fin de partie : le chat est effacé (le backend purge
                // aussi l'historique — un replay repart avec un chat vide)
                setRoom((prev) => (prev ? { ...prev, messages: [] } : prev));
                const estEscape = msg.game === 'ESCAPE_ROOM' || msg.winnerSide === 'COLLECTIF';
                const result = msg.gameResult ?? '';
                if (estEscape) {
                    if (result === 'ESCAPED') {
                        toast.success('🎉 Évasion réussie — GAGNÉ !');
                    } else {
                        toast.error('❌ Évasion échouée — temps écoulé !');
                    }
                } else {
                    toast.success('Partie terminée');
                }
                // Ne PAS re-fetch l'état : le message game_ended contient
                // déjà toutes les infos nécessaires (sessionId, winnerSide, gameResult)
                break;
            case 'xp_awarded':
                toast.success(`+${msg.xp ?? 0} XP gagnés !`);
                break;
            case 'investigation_result':
                toast.info(
                    msg.isTraitor
                        ? `Enquête : ce joueur est un traître ! (${msg.investigationsRemaining ?? '?'} restantes)`
                        : 'Enquête : ce joueur est innocent.'
                );
                break;
            case 'vote_ack':
                if (msg.changed) {
                    toast.warning('Tu as changé ton vote — il reste compté pour 1 seul vote.');
                } else {
                    toast.info('Vote enregistré');
                }
                break;
            case 'vote_progress':
                setVoteProgress({
                    received: msg.votesReceived ?? 0,
                    expected: msg.votesExpected ?? 0,
                });
                break;
            case 'vote_result':
                if (msg.revote) {
                    // Égalité au 1er vote : le serveur relance un vote
                    toast.warning('Égalité ! Le vote est refait — vous pouvez voter à nouveau.', { duration: 6000 });
                    break;
                }
                setVoteResult(msg);
                if (msg.isTie) {
                    toast.info('Égalité : personne n\u2019est exclu ce round.');
                } else {
                    toast.warning('Résultat du vote disponible');
                }
                break;
            case 'phase_started':
                if (msg.phase !== 'VOTE') setVoteProgress(null);
                if (msg.phase !== 'RESULT') setVoteResult(null);
                setPhaseDuration(msg.durationSeconds ?? null);
                if (msg.phase === 'VOTE') {
                    toast.warning('Le vote commence — exclusion dans quelques secondes !', { duration: 6000 });
                }
                toast.info(`Phase : ${PHASE_LABELS[msg.phase] ?? msg.phase ?? ''}`);
                fetchRoom(roomCode);
                break;
            case 'phase_ended':
                break;
            // —— Escape Room : retour explicite sur chaque événement d'énigme ——
            case 'puzzle_solved':
                toast.success(
                    `Énigme résolue pour toute l'équipe ! ${msg.resolues ?? ''}/${msg.requises ?? ''} requises.`
                );
                if (roomCode) fetchRoom(roomCode);
                break;
            case 'puzzle_wrong_attempt': {
                const restants = msg.attemptsLeft ?? 0;
                toast.warning(
                    `Mauvaise réponse — ${restants} essai(s) restant(s), partagés par toute l'équipe. Discutez avant de réessayer !`,
                    { duration: 6000 }
                );
                break;
            }
            case 'puzzle_skipped':
                toast.error(
                    'Énigme sautée : les 3 essais partagés ont été épuisés sans trouver la solution — la suivante démarre.',
                    { duration: 8000 }
                );
                if (roomCode) fetchRoom(roomCode);
                break;
            case 'clue_revealed':
                toast.info(
                    msg.ia
                        ? 'Indice IA révélé — il n\'est visible que par vous, partagez-le dans le chat !'
                        : 'Indice personnel révélé — il n\'est visible que par vous, partagez-le dans le chat !'
                );
                if (roomCode) fetchRoom(roomCode);
                break;
            default:
                if (roomCode) fetchRoom(roomCode);
                break;
        }
    };

    // Connexion WebSocket dès qu'on connaît le code du salon
    useEffect(() => {
        if (isGuest || !roomCode) return;
        const ws = new ReconnectingWebSocket(`/ws/rooms/${encodeURIComponent(roomCode)}`, handleWsMessage);
        wsRef.current = ws;
        return () => {
            ws.close();
            wsRef.current = null;
        };
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [isGuest, roomCode]);

    // Polling de secours (TB-04) — le WS reste la source principale
    useEffect(() => {
        if (isGuest || !roomCode) return;
        const t = window.setInterval(() => fetchRoom(roomCode), 4000);
        return () => window.clearInterval(t);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [isGuest, roomCode]);

    // Heartbeat : ping WS toutes les 20 s pour éviter les coupures idle
    useEffect(() => {
        if (isGuest || !roomCode) return;
        const t = window.setInterval(() => {
            if (wsRef.current?.isOpen()) wsRef.current.send({ type: 'ping' });
        }, 20000);
        return () => window.clearInterval(t);
    }, [isGuest, roomCode]);

    // Préférence /settings : rejoindre le vocal automatiquement
    const voiceAutoJoined = useRef(false);
    useEffect(() => {
        if (voiceAutoJoined.current || isGuest || !roomCode) return;
        if (localStorage.getItem('mc_voice_default') !== '1') return;
        if (myNumericId == null) return;
        voiceAutoJoined.current = true;
        // Petit délai : laisser le WS se connecter avant de rejoindre le vocal
        const t = window.setTimeout(() => void voice.join(), 1500);
        return () => window.clearTimeout(t);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [isGuest, roomCode, myNumericId]);

    const createRoom = async () => {
        if (isGuest) return;
        setLoading(true);
        try {
            const data = await apiFetch<RoomState>('/rooms', {
                method: 'POST',
                body: JSON.stringify({
                    game: gameType.toUpperCase(),
                    // Bornes backend : Traître 6-10, Escape Room 3-5
                    maxPlayers: isEscape ? 4 : 6,
                    debateSeconds: 120,
                    fillWithBots: withBots
                }),
            });
            const code = data?.code || data?.sessionCode || '';
            setRoomCode(code);
            localStorage.setItem('mc_room_code', code);
            localStorage.setItem('mc_room_game', gameType.toUpperCase());
            setRoom(data);
            toast.success(`Salon créé : ${code}`);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Création impossible');
        } finally {
            setLoading(false);
        }
    };

    const joinRoom = async (codeOverride?: string) => {
        if (isGuest) return;
        const code = (codeOverride ?? roomCodeInput).trim().toUpperCase();
        if (!code) {
            toast.info('Entre le code du salon (ex. ABC123) ou colle le lien reçu.');
            return;
        }
        setLoading(true);
        try {
            const data = await apiFetch<RoomState>(`/rooms/${encodeURIComponent(code)}/join`, {
                method: 'POST',
            });
            const resolved = data?.code || data?.sessionCode || code;
            setRoomCode(resolved);
            localStorage.setItem('mc_room_code', resolved);
            localStorage.setItem('mc_room_game', gameType.toUpperCase());
            setRoom(data);
            toast.success(`Salon rejoint : ${resolved}`);
        } catch (err) {
            // Codes d'erreur backend → messages compréhensibles
            const codeErr = err instanceof ApiError ? String(err.payload && typeof err.payload === 'object' ? (err.payload as any).erreur ?? '' : '') : '';
            const messages: Record<string, string> = {
                not_found: 'Salon introuvable — vérifie le code ou demande un nouveau lien.',
                expired: 'Ce salon a expiré (30 min sans activité). Crée-en un nouveau.',
                started: 'Cette partie a déjà commencé.',
                full: 'Ce salon est complet.',
                kicked: 'Tu as été exclu de ce salon.',
                already_playing: 'Tu es déjà dans une autre partie — quitte-la d\'abord.',
            };
            toast.error(messages[codeErr] ?? (err instanceof ApiError ? err.message : 'Impossible de rejoindre'));
        } finally {
            setLoading(false);
        }
    };

    const startGame = async () => {
        if (!roomCode || isGuest) return;
        try {
            await apiFetch(`/rooms/${encodeURIComponent(roomCode)}/start`, { method: 'POST' });
            fetchRoom(roomCode);
            toast.success('Partie lancée');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Impossible de lancer');
        }
    };

    const sendChat = () => {
        const text = chatText.trim();
        if (!text) return;
        if (!wsSend({ type: 'chat', text })) {
            toast.error('Connexion perdue — message non envoyé, réessayez.');
            return; // on garde le texte pour ne pas le perdre
        }
        setChatText('');
    };

    // Partage un indice personnel directement dans le chat de la salle
    const shareClueToChat = (text: string) => {
        const t = text.trim();
        if (!t) return;
        if (!wsSend({ type: 'chat', text: `💡 Indice : ${t}` })) {
            toast.error('Connexion perdue — indice non partagé, réessayez.');
        }
    };

    const submitAnswer = () => {
        const text = answer.trim();
        if (!text) return;
        if (isEscape) {
            if (!activePuzzle?.puzzleId) {
                toast.info('Aucune énigme en cours pour le moment.');
                return;
            }
            wsSend({ type: 'puzzle_answer', puzzleId: activePuzzle.puzzleId, solution: text });
        } else if (isTraitor && currentPhase === 'VOTE') {
            toast.info('En phase de vote : cliquez sur un joueur pour voter.');
            return;
        } else {
            toast.info('Utilisez le chat pour échanger pendant le débat.');
            return;
        }
        setAnswer('');
    };

    const votePlayer = (targetPlayerId?: number) => {
        if (!isRunning) return;
        wsSend({ type: 'vote', ...(targetPlayerId != null ? { targetId: targetPlayerId } : {}) });
    };

    const investigatePlayer = (targetPlayerId?: number) => {
        if (!isRunning || targetPlayerId == null) return;
        wsSend({ type: 'investigate', targetId: targetPlayerId });
    };

    const revealClue = (puzzleId?: number) => {
        if (puzzleId == null) return;
        wsSend({ type: 'reveal_clue', puzzleId });
    };

    const revealCarte = () => {
        wsSend({ type: 'mission_reveal' });
    };

    const leaveRoom = async () => {
        if (roomCode && !isGuest) {
            try {
                await apiFetch(`/rooms/${encodeURIComponent(roomCode)}/leave`, { method: 'POST' });
            } catch {
                // ignore
            }
        }
        localStorage.removeItem('mc_room_code');
        localStorage.removeItem('mc_room_game');
        wsRef.current?.send({ type: 'leave_game' });
        setRoomCode('');
        setRoom(null);
        setMyRole(null);
        setMyMission(null);
        setMyFragment(null);
        setFragmentRevealed(false);
        setTraitorAllies([]);
        setGameEnd(null);
        setVoteResult(null);
        setVoteProgress(null);
        setChatText('');
    };

    /** Retour au lobby pour rejouer la même salle (backend /replay). */
    const replayRoom = async () => {
        if (!roomCode || isGuest) return;
        try {
            await apiFetch(`/rooms/${encodeURIComponent(roomCode)}/replay`, { method: 'POST', body: '{}' });
        } catch {
            // ignore
        }
        setGameEnd(null);
        setVoteResult(null);
        setVoteProgress(null);
        setMyRole(null);
        setMyMission(null);
        setMyFragment(null);
        setFragmentRevealed(false);
        setTraitorAllies([]);
        await fetchRoom(roomCode);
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
                ) : multiplayerLocked ? (
                    <LockedZone
                        embedded
                        title={isEscape ? 'Escape Room Coopératif' : 'Place du Traître'}
                        subtitle={
                            isEscape
                                ? 'Ce mode multijoueur s\u2019ouvre après une partie de Place du Traître.'
                                : 'Ce mode multijoueur s\u2019ouvre après avoir terminé les 4 lieux de la ville (Bibliothèque, Forêt, Laboratoire, Arène).'
                        }
                        accentColor="#f5c542"
                        prerequisite={isEscape ? 'une partie de Place du Traître' : 'les 4 lieux solo de la ville'}
                    />
                ) : (
                    <>
                        <div className="mc-card" style={{ padding: '1.35rem', marginBottom: '1.25rem', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12, background: 'rgba(9,14,30,0.92)' }}>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                                <img src={activeAvatar.src} alt={activeAvatar.label} style={{ width: 58, height: 58, borderRadius: '50%', objectFit: 'cover', border: '2px solid #f5c542' }} />
                                <div>
                                    <h1 style={{ margin: 0, fontSize: '1.45rem' }}>
                                        {isEscape ? 'Escape Room Coopératif' : 'Place du Traître'}
                                    </h1>
                                    {/* Mon profil : pseudo + email (avatar à gauche) */}
                                    {!isGuest && user && (
                                        <div style={{ color: '#cbd5e1', fontSize: '0.85rem', marginTop: 2 }}>
                                            <strong style={{ color: '#f8fafc' }}>{user.username || 'Joueur'}</strong>
                                            {user.email ? <span style={{ color: '#94a3b8' }}> · {user.email}</span> : null}
                                            {user.level ? <span style={{ color: '#f5c542' }}> · Nv.{user.level}</span> : null}
                                        </div>
                                    )}
                                    <div style={{ color: '#94a3b8', fontSize: '0.88rem' }}>
                                        Code salon : <strong style={{ color: '#f5c542', letterSpacing: 2 }}>{room?.code || roomCode || 'Aucun'}</strong>
                                        {(room?.code || roomCode) && isLobby && (
                                            <button
                                                type="button"
                                                className="mc-btn-secondary"
                                                style={{ marginLeft: 10, padding: '0.2rem 0.7rem', fontSize: '0.78rem' }}
                                                title="Copier le lien d'invitation pour tes collègues"
                                                onClick={() => {
                                                    const lien = `${window.location.origin}/join/${room?.code || roomCode}`;
                                                    void navigator.clipboard.writeText(lien).then(
                                                        () => toast.success('Lien d\u2019invitation copié !'),
                                                        () => toast.info(`Lien : ${lien}`)
                                                    );
                                                }}
                                            >
                                                🔗 Copier le lien
                                            </button>
                                        )}
                                        {isRunning && currentPhase && (
                                            <span style={{ marginLeft: 10, color: '#38bdf8' }}>
                                                · {PHASE_LABELS[currentPhase] ?? currentPhase}
                                                {room?.currentRound ? ' · Round ' + room.currentRound : ''}
                                            </span>
                                        )}
                                        {isRunning && isTraitor && typeof room?.traitresRestants === 'number' && (
                                            <span style={{ marginLeft: 10, color: '#f87171', fontWeight: 700 }}>
                                                🎭 Traîtres restants : {room.traitresRestants}
                                            </span>
                                        )}
                                    </div>
                                </div>
                            </div>

                            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', alignItems: 'center' }}>
                                {!roomCode ? (
                                    <>
                                        <label style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#cbd5e1', fontSize: '0.85rem', cursor: 'pointer' }}>
                                            <input
                                                type="checkbox"
                                                checked={withBots}
                                                onChange={(e) => setWithBots(e.target.checked)}
                                                style={{ accentColor: '#f5c542' }}
                                            />
                                            Remplir avec des IA
                                        </label>
                                        <button type="button" className="mc-btn" onClick={createRoom} disabled={loading}>
                                            {loading ? 'Création...' : 'Créer un salon'}
                                        </button>
                                        <input
                                            className="mc-input"
                                            placeholder="Code salon"
                                            value={roomCodeInput}
                                            onChange={(e) => setRoomCodeInput(e.target.value.toUpperCase())}
                                            onKeyDown={(e) => { if (e.key === 'Enter') void joinRoom(); }}
                                            style={{ width: 140, textTransform: 'uppercase' }}
                                        />
                                        <button type="button" className="mc-btn-secondary" onClick={() => joinRoom()} disabled={loading}>
                                            {loading ? 'Connexion...' : 'Rejoindre'}
                                        </button>
                                    </>
                                ) : (
                                    <>
                                        {isLobby && (
                                            <>
                                                <button
                                                    type="button"
                                                    className="mc-btn"
                                                    onClick={startGame}
                                                    disabled={!isHost || !peutDemarrer}
                                                    title={!isHost
                                                        ? 'Seul l\'hôte peut lancer — la partie démarre automatiquement dès que le quota de joueurs est atteint'
                                                        : !peutDemarrer
                                                            ? `En attente de joueurs — minimum ${minPlayers} (${joueursActifs}/${minPlayers})`
                                                            : undefined}
                                                    style={!isHost || !peutDemarrer
                                                        ? { opacity: 0.45, cursor: 'not-allowed' }
                                                        : undefined}
                                                >
                                                    Lancer
                                                </button>
                                                {avecIA && (
                                                    <span style={{ color: '#c084fc', fontSize: '0.8rem', alignSelf: 'center' }}>
                                                        ⏳ En attente d&apos;invités — les IA compléteront les places restantes
                                                        {autoStartDans != null && autoStartDans > 0
                                                            ? ` · départ auto dans ${autoStartDans}s`
                                                            : ' · départ automatique imminent'}
                                                    </span>
                                                )}
                                                {!avecIA && peutDemarrer && autoStartDans != null && autoStartDans > 0 && (
                                                    <span style={{ color: '#38bdf8', fontSize: '0.8rem', alignSelf: 'center' }}>
                                                        ⏱️ Départ automatique dans {autoStartDans}s — vous pouvez encore inviter
                                                    </span>
                                                )}
                                                {!avecIA && !peutDemarrer && (
                                                    <span style={{ color: '#94a3b8', fontSize: '0.8rem', alignSelf: 'center' }}>
                                                        {joueursActifs}/{minPlayers} joueurs — démarrage automatique
                                                    </span>
                                                )}
                                            </>
                                        )}
                                        <button type="button" className="mc-btn-secondary" onClick={leaveRoom}>
                                            Quitter
                                        </button>
                                    </>
                                )}
                            </div>
                        </div>

                        {/* Ligne du haut : rôle + chronomètre + micro — même niveau */}
                        {room && (
                            <div style={{ display: 'flex', gap: '0.9rem', alignItems: 'stretch', flexWrap: 'wrap', marginBottom: '1.25rem' }}>
                                {myRole && isRunning && (
                                    <div
                                        className="mc-card"
                                        style={{
                                            flex: '1 1 200px',
                                            minWidth: 0,
                                            padding: '0.9rem 1.25rem',
                                            marginBottom: 0,
                                            borderColor: myRole === 'TRAITOR' ? 'rgba(239,68,68,0.6)' : 'rgba(34,197,94,0.5)',
                                            background: 'rgba(9,14,30,0.92)',
                                            color: '#f8fafc',
                                            fontWeight: 700,
                                            display: 'flex',
                                            alignItems: 'center',
                                        }}
                                    >
                                        Votre rôle : {ROLE_LABELS[myRole] ?? myRole}
                                        {myRole === 'TRAITOR' && ' — ne vous faites pas démasquer !'}
                                    </div>
                                )}
                                {isRunning && phaseEndsAt && (
                                    <div style={{ flex: '1 1 260px', minWidth: 0, display: 'flex' }}>
                                        <PhaseTimer phaseEndsAt={phaseEndsAt} currentPhase={currentPhase} duration={phaseDuration} />
                                    </div>
                                )}
                                <div style={{ flex: '0 1 340px', minWidth: 0, display: 'flex' }}>
                                    <VoiceBar voice={voice} voiceIssue={voiceIssue} />
                                </div>
                            </div>
                        )}

                        {/* Rangée : carte mission (gauche) + joueurs (droite) — même niveau */}
                        {room && (
                            <div style={{ display: 'flex', gap: '1.15rem', alignItems: 'stretch', flexWrap: 'wrap', marginBottom: '1.15rem' }}>
                                {isRunning && (myMission || (isTraitor && myRole === 'TRAITOR')) && (
                                    <div style={{ flex: '0 1 340px', minWidth: 280, display: 'flex', flexDirection: 'column', gap: '0.9rem' }}>
                                        {/* Traître : pas de mission */}
                                        {isTraitor && myRole === 'TRAITOR' && (
                                            <div
                                                className="mc-card"
                                                style={{
                                                    padding: '0.9rem 1.25rem',
                                                    borderColor: 'rgba(239,68,68,0.5)',
                                                    background: 'rgba(9,14,30,0.92)',
                                                    color: '#fca5a5',
                                                    fontWeight: 600,
                                                    fontSize: '0.9rem',
                                                }}
                                            >
                                                Vous êtes le Traître : vous n&apos;avez <strong>aucune mission</strong>.
                                                Les innocents en ont tous une — faites-les parler pour deviner les leurs et démasquer qui bluffe !
                                            </div>
                                        )}
                                        {myRole === 'TRAITOR' && traitorAllies.length > 0 && (
                                            <div
                                                className="mc-card"
                                                style={{
                                                    padding: '0.9rem 1.25rem',
                                                    borderColor: 'rgba(239,68,68,0.55)',
                                                    background: 'rgba(127,29,29,0.35)',
                                                    color: '#fecaca',
                                                    fontWeight: 700,
                                                    fontSize: '0.9rem',
                                                }}
                                            >
                                                🤝 Vos alliés traîtres : {traitorAllies.map((a) => a.name).filter(Boolean).join(', ')}
                                                <div style={{ fontWeight: 500, fontSize: '0.8rem', color: '#fca5a5', marginTop: 4 }}>
                                                    Le serveur accepte un vote sur un allié — c&apos;est possible mais dangereux : il serait exclu !
                                                </div>
                                            </div>
                                        )}
                                        {myMission && (
                                            <div
                                                className="mc-card"
                                                style={{
                                                    padding: '0.7rem 1rem',
                                                    borderColor: 'rgba(56,189,248,0.5)',
                                                    background: 'rgba(9,14,30,0.92)',
                                                    color: '#e0f2fe',
                                                    fontWeight: 600,
                                                    fontSize: '0.85rem',
                                                    textAlign: 'center',
                                                }}
                                            >
                                                🎯 Votre mission secrète : <em>{myMission}</em>
                                                {myFragment?.type === 'CARTE' && myFragment.objet && (
                                                    <CarteMission
                                                        objet={myFragment.objet}
                                                        revealed={fragmentRevealed}
                                                        onReveal={revealCarte}
                                                    />
                                                )}
                                            </div>
                                        )}
                                    </div>
                                )}
                                <div style={{ flex: '0 1 340px', minWidth: 260, maxWidth: 340, display: 'flex' }}>
                                    <PlayersCard
                                        players={players}
                                        isRunning={isRunning}
                                        isLobby={isLobby}
                                        isTraitor={isTraitor}
                                        currentPhase={currentPhase}
                                        myUserId={myUserId}
                                        onVote={votePlayer}
                                        onInvestigate={investigatePlayer}
                                        allies={traitorAllies}
                                    />
                                </div>
                                {/* Règles du jeu à côté de la liste des joueurs —
                                    même niveau, pas d'espace vide dans le lobby */}
                                {(isTraitor || isEscape) && (
                                    <div style={{ flex: '1 1 320px', minWidth: 260, display: 'flex' }}>
                                        {isTraitor ? <TraitreHelpCard /> : <EscapeHelpCard />}
                                    </div>
                                )}
                                {/* Vote : à côté des joueurs, taille réduite —
                                    cliquer un joueur vote directement */}
                                {isRunning && currentPhase === 'VOTE' && (
                                    <div style={{ flex: '0 1 300px', minWidth: 240, maxWidth: 300 }}>
                                        <VotePanel
                                            players={players}
                                            myUserId={myUserId}
                                            voteProgress={voteProgress}
                                            allies={traitorAllies}
                                            onVote={votePlayer}
                                        />
                                    </div>
                                )}
                            </div>
                        )}

                        {/* Résultat du vote : qui est sorti, qui reste */}
                        {currentPhase === 'RESULT' && voteResult && (
                            <VoteResultCard
                                voteResult={voteResult}
                                players={players}
                                gameEnded={!!(gameEnd || roomStatus === 'FINISHED')}
                            />
                        )}

                        {/* Fin de partie : vainqueurs + rôles révélés + XP +
                            feedback + Rejouer/Quitter — ne dépend QUE de
                            gameEnd ou d'un état/phase FINISHED : la carte
                            de fin doit TOUJOURS apparaître en fin de partie. */}
                        {(gameEnd || roomStatus === 'FINISHED' || currentPhase === 'FINISHED') && (
                            <GameEndCard
                                gameEnd={gameEnd || { sessionId: room?.sessionId ?? 0, winnerSide: room?.winnerSide, gameResult: room?.gameResult, code: room?.code }}
                                onReplay={replayRoom}
                                onLeave={leaveRoom}
                            />
                        )}

                        {room && (
                            <>
                            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: '1.15rem', alignItems: 'start' }}>
                                <div style={{ display: 'flex', flexDirection: 'column', gap: '1.15rem' }}>
                                    {isEscape ? (
                                        isRunning ? (
                                            <EscapeCard
                                                puzzles={room.puzzles ?? []}
                                                activePuzzle={activePuzzle}
                                                answer={answer}
                                                onAnswerChange={setAnswer}
                                                onSubmit={submitAnswer}
                                                onRevealClue={revealClue}
                                                onShareClue={shareClueToChat}
                                            />
                                        ) : null
                                    ) : isTraitor ? (
                                        isRunning ? (
                                            <PhaseInfoCard isTraitorRole={myRole === 'TRAITOR'} currentPhase={currentPhase} />
                                        ) : null
                                    ) : (
                                        <PhaseInfoCard isTraitorRole={myRole === 'TRAITOR'} currentPhase={currentPhase} />
                                    )}
                                </div>

                            </div>
                            </>
                        )}

                        {/* Chat en panneau latéral rétractable — historique
                            conservé pendant tous les rounds, effacé à la
                            fin de partie (game_ended). */}
                        {room && (
                            <>
                                {!chatOpen && (
                                    <button
                                        type="button"
                                        onClick={() => setChatOpen(true)}
                                        title="Ouvrir le chat"
                                        style={{
                                            position: 'fixed',
                                            right: '1rem',
                                            bottom: '1rem',
                                            zIndex: 60,
                                            width: 52,
                                            height: 52,
                                            borderRadius: '50%',
                                            border: '2px solid rgba(245,197,66,0.6)',
                                            background: 'rgba(9,14,30,0.95)',
                                            color: '#f5c542',
                                            cursor: 'pointer',
                                            display: 'flex',
                                            alignItems: 'center',
                                            justifyContent: 'center',
                                            boxShadow: '0 4px 18px rgba(0,0,0,0.5)',
                                        }}
                                    >
                                        <MessageSquare size={22} />
                                    </button>
                                )}
                                {chatOpen && (
                                    <div
                                        style={{
                                            position: 'fixed',
                                            right: '1rem',
                                            top: '4.5rem',
                                            bottom: '1rem',
                                            width: 'min(360px, calc(100vw - 2rem))',
                                            zIndex: 60,
                                            display: 'flex',
                                            flexDirection: 'column',
                                        }}
                                    >
                                        <button
                                            type="button"
                                            onClick={() => setChatOpen(false)}
                                            title="Réduire le chat"
                                            style={{
                                                alignSelf: 'flex-end',
                                                marginBottom: 6,
                                                background: 'rgba(9,14,30,0.9)',
                                                border: '1px solid rgba(148,163,184,0.35)',
                                                borderRadius: 8,
                                                color: '#94a3b8',
                                                cursor: 'pointer',
                                                padding: '4px 10px',
                                                fontSize: '0.8rem',
                                            }}
                                        >
                                            ✕ Réduire
                                        </button>
                                        <div style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
                                            <ChatCard
                                                messages={room.messages ?? []}
                                                chatText={chatText}
                                                onChatChange={setChatText}
                                                onSend={sendChat}
                                                fillHeight
                                            />
                                        </div>
                                    </div>
                                )}
                            </>
                        )}
                    </>
                )}
            </div>
        </div>
    );
}

/** Barre de chat vocal : activer le micro, muet, pairs connectés + flux audio distants. */
function VoiceBar({ voice, voiceIssue }: { voice: ReturnType<typeof useVoiceChat>; voiceIssue?: string | null }) {
    const { active, muted, peers, remoteStreams, error, join, leave, toggleMute } = voice;

    return (
        <div
            className="mc-card"
            style={{
                padding: '0.7rem 1rem',
                marginBottom: 0,
                display: 'flex',
                alignItems: 'center',
                gap: '0.75rem',
                flexWrap: 'wrap',
                background: 'rgba(9,14,30,0.92)',
                borderColor: active ? 'rgba(34,197,94,0.55)' : 'rgba(148,163,184,0.3)',
                height: '100%',
                boxSizing: 'border-box',
            }}
        >
            {/* Flux audio distants (cachés) */}
            <div style={{ display: 'none' }} aria-hidden>
                {[...remoteStreams.entries()].map(([uid, stream]) => (
                    <audio
                        key={uid}
                        autoPlay
                        playsInline
                        ref={(el) => {
                            if (el && el.srcObject !== stream) el.srcObject = stream;
                        }}
                    />
                ))}
            </div>

            {error || voiceIssue ? (
                <span style={{ color: '#fca5a5', fontSize: '0.82rem' }}>{error || voiceIssue}</span>
            ) : active ? (
                <>
                    <button
                        type="button"
                        className={muted ? 'mc-btn-secondary' : 'mc-btn'}
                        onClick={toggleMute}
                        title={muted ? 'Réactiver le micro' : 'Couper le micro'}
                    >
                        {muted ? <MicOff size={16} /> : <Mic size={16} />}
                        {muted ? 'Muet' : 'Micro actif'}
                    </button>
                    <button type="button" className="mc-btn-secondary" onClick={leave} title="Quitter le vocal">
                        <PhoneOff size={16} /> Quitter
                    </button>
                    <span style={{ color: '#94a3b8', fontSize: '0.85rem' }}>
                        {peers > 0 ? `${peers} pair${peers > 1 ? 's' : ''} en vocal` : 'En vocal — en attente de pairs…'}
                    </span>
                </>
            ) : (
                <>
                    <button type="button" className="mc-btn-secondary" onClick={() => void join()}>
                        <Mic size={16} /> Rejoindre le vocal
                    </button>
                    <span style={{ color: '#64748b', fontSize: '0.82rem' }}>
                        Parlez avec les autres joueurs (micro)
                    </span>
                </>
            )}
        </div>
    );
}

function PlayersCard({
    players,
    isRunning,
    isLobby,
    isTraitor,
    currentPhase,
    myUserId,
    onVote,
    onInvestigate,
    allies,
}: {
    players: RoomPlayer[];
    isRunning: boolean;
    isLobby: boolean;
    isTraitor: boolean;
    currentPhase: string;
    myUserId?: number | string;
    onVote: (playerId?: number) => void;
    onInvestigate: (playerId?: number) => void;
    allies?: Array<{ playerId?: number; name?: string }>;
}) {
    const displayName = (p: RoomPlayer) => p.pseudo || p.username || 'Joueur';
    return (
        <div className="mc-card" style={{ padding: '0.85rem 1rem', background: 'rgba(9,14,30,0.92)', width: '100%' }}>
            <h3 style={{ marginTop: 0, marginBottom: '0.6rem', fontSize: '1rem', display: 'flex', alignItems: 'center', gap: 8 }}>
                <Users size={16} color="#f5c542" /> Joueurs ({players.length})
            </h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                {players.map((p, i) => {
                    const estAllie = allies?.some((a) => a.playerId != null && a.playerId === p.playerId);
                    const clickable =
                        isRunning &&
                        p.playerId != null &&
                        String(p.userId) !== String(myUserId) &&
                        p.status !== 'LEFT' &&
                        p.status !== 'REPLACED_BY_BOT' &&
                        p.status !== 'EXCLUDED';
                    const action =
                        currentPhase === 'VOTE'
                            ? estAllie
                                ? 'Allié traître — voter pour lui est possible mais dangereux !'
                                : 'Cliquer pour voter'
                            : isTraitor && currentPhase === 'INVESTIGATION'
                                ? 'Cliquer pour enquêter'
                                : undefined;
                    return (
                        <div
                            key={p.playerId ?? i}
                            onClick={() => {
                                if (!clickable) return;
                                if (currentPhase === 'VOTE') onVote(p.playerId);
                                else if (isTraitor && currentPhase === 'INVESTIGATION') onInvestigate(p.playerId);
                            }}
                            style={{
                                display: 'flex',
                                justifyContent: 'space-between',
                                alignItems: 'center',
                                padding: '0.3rem 0.6rem',
                                borderRadius: 8,
                                background: 'rgba(15,23,42,0.85)',
                                cursor: clickable ? 'pointer' : 'default',
                                fontSize: '0.85rem',
                            }}
                            title={action}
                        >
                            <span>
                                {displayName(p)}
                                {p.isHost && <span style={{ color: '#f5c542', marginLeft: 6, fontSize: '0.68rem' }}>hôte</span>}
                                {p.isBot && <span style={{ color: '#38bdf8', marginLeft: 6, fontSize: '0.68rem' }}>IA</span>}
                                {isLobby && p.isReady && <span style={{ color: '#22c55e', marginLeft: 6, fontSize: '0.68rem' }}>prêt</span>}
                                {p.status === 'EXCLUDED' && <span style={{ color: '#fca5a5', marginLeft: 6, fontSize: '0.68rem', fontWeight: 700 }}>EXCLU</span>}
                                {estAllie && <span style={{ color: '#f87171', marginLeft: 6, fontSize: '0.68rem', fontWeight: 700 }}>🤝 allié</span>}
                            </span>
                            {currentPhase === 'VOTE' && clickable && <Vote size={14} color="#f5c542" />}
                            {isTraitor && currentPhase === 'INVESTIGATION' && clickable && <Search size={14} color="#38bdf8" />}
                        </div>
                    );
                })}
            </div>
        </div>
    );
}

/** Carte « Comment jouer » — rappel des règles du Traître. */
function TraitreHelpCard() {
    const regles = [
        {
            icon: '🃏',
            titre: 'Carte secrète commune',
            texte: 'Tous les innocents reçoivent la MÊME carte mystère. Le traître, lui, n\u2019en a pas — il doit bluffer.',
        },
        {
            icon: '🎭',
            titre: 'Rôles secrets',
            texte: 'Votre rôle vous est révélé en privé. Ne le montrez jamais — et les traîtres connaissent leurs alliés.',
        },
        {
            icon: '💬',
            titre: 'Discuter ensemble',
            texte: 'Donnez UN mot lié à votre carte sans la nommer. Celui qui ne connaît pas la carte ou qui se contredit est suspect.',
        },
        {
            icon: '🗳️',
            titre: 'Vote d\u2019exclusion',
            texte: 'Cliquez sur un joueur pour voter son exclusion. Le plus voté sort et sa carte est révélée — traître démasqué = progression.',
        },
    ];
    return (
        <div className="mc-card" style={{ padding: '1rem 1.15rem', background: 'rgba(9,14,30,0.92)', borderColor: 'rgba(239,68,68,0.35)' }}>
            <h3 style={{ marginTop: 0, fontSize: '0.95rem' }}>🗡️ Comment jouer — Place du Traître</h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                {regles.map((r) => (
                    <div key={r.titre} style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
                        <span style={{ fontSize: '1.05rem', lineHeight: 1.3 }}>{r.icon}</span>
                        <div>
                            <strong style={{ color: '#f5c542', fontSize: '0.85rem' }}>{r.titre}</strong>
                            <div style={{ color: '#cbd5e1', fontSize: '0.82rem', lineHeight: 1.35 }}>{r.texte}</div>
                        </div>
                    </div>
                ))}
            </div>
        </div>
    );
}

/** Carte « Comment jouer » — rappel des règles coopératives de l'Escape Room. */
function EscapeHelpCard() {
    const regles = [
        {
            icon: '💬',
            titre: 'Discuter ensemble',
            texte: 'Avant de répondre à l\u2019énigme, discutez ensemble dans le chat et mettez-vous d\u2019accord sur une seule réponse.',
        },
        {
            icon: '🔒',
            titre: 'Indices personnels',
            texte: 'Chaque joueur reçoit des indices secrets différents. Révélez les vôtres et partagez-les dans le chat — personne ne peut gagner seul.',
        },
        {
            icon: '⚠️',
            titre: 'Essais partagés',
            texte: 'Les 3 essais sont communs à toute l\u2019équipe. Si l\u2019énigme est sautée, c\u2019est que les 3 réponses ont été fausses.',
        },
        {
            icon: '🎯',
            titre: 'Une énigme = toute l\u2019équipe',
            texte: 'Quand quelqu\u2019un résout l\u2019énigme active, elle est résolue pour tout le monde et la suivante démarre.',
        },
    ];
    return (
        <div className="mc-card" style={{ padding: '1rem 1.15rem', background: 'rgba(9,14,30,0.92)', borderColor: 'rgba(139,92,246,0.35)' }}>
            <h3 style={{ marginTop: 0, fontSize: '0.95rem' }}>🗝️ Comment jouer — Escape Room</h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                {regles.map((r) => (
                    <div key={r.titre} style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
                        <span style={{ fontSize: '1.05rem', lineHeight: 1.3 }}>{r.icon}</span>
                        <div>
                            <strong style={{ color: '#f5c542', fontSize: '0.85rem' }}>{r.titre}</strong>
                            <div style={{ color: '#cbd5e1', fontSize: '0.82rem', lineHeight: 1.35 }}>{r.texte}</div>
                        </div>
                    </div>
                ))}
            </div>
        </div>
    );
}

function EscapeCard({
    puzzles,
    activePuzzle,
    answer,
    onAnswerChange,
    onSubmit,
    onRevealClue,
    onShareClue,
}: {
    puzzles: RoomPuzzle[];
    activePuzzle: RoomPuzzle | null;
    answer: string;
    onAnswerChange: (v: string) => void;
    onSubmit: () => void;
    onRevealClue: (puzzleId?: number) => void;
    onShareClue?: (text: string) => void;
}) {
    const statusLabel = (st?: string) =>
        st === 'SOLVED' ? 'Résolue' : st === 'IN_PROGRESS' ? 'En cours' : st === 'SKIPPED' ? 'Sautée' : 'Verrouillée';
    const statusColor = (st?: string) =>
        st === 'SOLVED' ? '#22c55e' : st === 'IN_PROGRESS' ? '#f5c542' : '#64748b';
    return (
        <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)' }}>
            <h3 style={{ marginTop: 0 }}>Énigmes à résoudre</h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10, marginBottom: '0.85rem' }}>
                {puzzles.map((pz) => {
                    const isActive = pz.puzzleId != null && pz.puzzleId === activePuzzle?.puzzleId;
                    return (
                        <div
                            key={pz.puzzleId ?? pz.order}
                            style={{
                                padding: '0.7rem 0.85rem',
                                borderRadius: 10,
                                background: 'rgba(15,23,42,0.85)',
                                border: isActive ? '1px solid rgba(245,197,66,0.5)' : '1px solid rgba(148,163,184,0.15)',
                            }}
                        >
                            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                                <strong style={{ color: '#f8fafc' }}>{pz.title || 'Énigme ' + (pz.order ?? '')}</strong>
                                <span style={{ fontSize: '0.75rem', color: statusColor(pz.status) }}>{statusLabel(pz.status)}</span>
                            </div>
                            {pz.status === 'SKIPPED' && (
                                <div style={{ color: '#f87171', fontSize: '0.75rem', marginTop: 3 }}>
                                    ⚠️ Sautée : 3 essais partagés épuisés sans trouver la solution.
                                </div>
                            )}
                            {pz.status === 'IN_PROGRESS' && (
                                <>
                                    {pz.description && (
                                        <div style={{ color: '#cbd5e1', fontSize: '0.85rem', marginTop: 4 }}>{pz.description}</div>
                                    )}
                                    {(pz.clues ?? []).map((c) =>
                                        c.revealed && c.clueText ? (
                                            <div key={c.clueId} style={{ color: '#f5c542', fontSize: '0.82rem', marginTop: 4, display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                                                <span>Indice : {c.clueText}</span>
                                                {onShareClue && (
                                                    <button
                                                        type="button"
                                                        className="mc-btn-secondary"
                                                        style={{ padding: '1px 8px', fontSize: '0.7rem' }}
                                                        title="Envoyer cet indice dans le chat pour toute l'équipe"
                                                        onClick={() => onShareClue(c.clueText ?? '')}
                                                    >
                                                        📤 Partager
                                                    </button>
                                                )}
                                            </div>
                                        ) : null
                                    )}
                                    <div style={{ display: 'flex', gap: 6, marginTop: 8 }}>
                                        <input
                                            className="mc-input"
                                            value={isActive ? answer : ''}
                                            onChange={(e) => {
                                                if (isActive) onAnswerChange(e.target.value);
                                            }}
                                            placeholder="Votre réponse..."
                                            style={{ flex: 1 }}
                                            disabled={!isActive}
                                        />
                                        <button
                                            type="button"
                                            className="mc-btn"
                                            disabled={!isActive}
                                            onClick={onSubmit}
                                        >
                                            OK
                                        </button>
                                        <button
                                            type="button"
                                            className="mc-btn-secondary"
                                            title="Révéler un indice"
                                            onClick={() => onRevealClue(pz.puzzleId)}
                                        >
                                            Indice
                                        </button>
                                    </div>
                                </>
                            )}
                        </div>
                    );
                })}
                {puzzles.length === 0 && (
                    <p style={{ color: '#94a3b8', margin: 0 }}>En attente du lancement de la partie...</p>
                )}
            </div>
        </div>
    );
}

function PhaseInfoCard({ isTraitorRole, currentPhase }: { isTraitorRole: boolean; currentPhase: string }) {
    const hint =
        currentPhase === 'INSTRUCTIONS'
            ? 'Lisez les règles — les rôles seront révélés secrètement à chacun.'
            : currentPhase === 'ROLE_REVEAL'
                ? 'Votre rôle secret arrive... ne le montrez à personne !'
                : currentPhase === 'INVESTIGATION' || currentPhase === 'DEBATE'
                    ? isTraitorRole
                        ? 'Discussion : vous n’avez pas de carte — écoutez les innocents donner leur mot lié et imitez-les sans vous contredire !'
                        : 'Discussion : donnez UN mot lié à votre carte SANS la nommer. Révélez-la pour prouver votre innocence — celui qui ne peut pas est le traître !'
                    : currentPhase === 'VOTE'
                            ? 'Vote : cliquez sur un joueur dans la liste pour voter son exclusion.'
                            : currentPhase === 'RESULT'
                                ? 'Résultat : regardez qui a été exclu et son rôle révélé.'
                                : 'La partie va bientôt commencer...';
    return (
        <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)' }}>
            <h3 style={{ marginTop: 0 }}>{currentPhase ? PHASE_LABELS[currentPhase] ?? 'Défi en cours' : 'Défi en cours'}</h3>
            <p style={{ color: '#cbd5e1' }}>{hint}</p>
        </div>
    );
}

function ChatCard({
    messages,
    chatText,
    onChatChange,
    onSend,
    fillHeight,
}: {
    messages: RoomMessage[];
    chatText: string;
    onChatChange: (v: string) => void;
    onSend: () => void;
    fillHeight?: boolean;
}) {
    const scrollRef = useRef<HTMLDivElement>(null);

    // Auto-scroll en bas à chaque nouveau message
    useEffect(() => {
        const el = scrollRef.current;
        if (el) el.scrollTop = el.scrollHeight;
    }, [messages.length]);

    return (
        <div
            className="mc-card"
            style={{
                padding: '1.25rem',
                background: 'rgba(9,14,30,0.92)',
                ...(fillHeight
                    ? { flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }
                    : {}),
            }}
        >
            <h3 style={{ marginTop: 0, display: 'flex', alignItems: 'center', gap: 8 }}>
                <MessageSquare size={18} color="#f5c542" /> Communication d&apos;équipe
            </h3>
            <div
                ref={scrollRef}
                style={{
                    ...(fillHeight ? { flex: 1, minHeight: 0 } : { maxHeight: 340 }),
                    overflowY: 'auto',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 6,
                    marginBottom: '0.85rem',
                }}
            >
                {messages.length === 0 && (
                    <div style={{ fontSize: '0.85rem', color: '#64748b' }}>Aucun message pour le moment.</div>
                )}
                {messages.map((m, i) => {
                    // Heures des messages persistés : "2026-12-25T01:54:01.408928" → HH:MM
                    let heure = '';
                    if (m.time) {
                        const t = m.time.length >= 16 ? m.time.slice(11, 16) : m.time;
                        heure = t;
                    }
                    return (
                        <div key={i} style={{ fontSize: '0.9rem', color: '#e2e8f0', wordBreak: 'break-word' }}>
                            {heure && (
                                <span style={{ color: '#475569', fontSize: '0.75rem', marginRight: 6 }}>{heure}</span>
                            )}
                            <strong style={{ color: '#f5c542' }}>{m.pseudo || m.sender || 'Joueur'} :</strong> {m.text}
                        </div>
                    );
                })}
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
                <input
                    className="mc-input"
                    value={chatText}
                    onChange={(e) => onChatChange(e.target.value)}
                    onKeyDown={(e) => e.key === 'Enter' && onSend()}
                    placeholder="Partager un indice..."
                />
                <button type="button" className="mc-btn-secondary" onClick={onSend}>
                    <Send size={16} />
                </button>
            </div>
        </div>
    );
}

/** Chronomètre de phase : temps restant + durée totale + heure de fin exacte. */
function PhaseTimer({ phaseEndsAt, currentPhase, duration }: { phaseEndsAt: string; currentPhase: string; duration?: number | null }) {
    const [remaining, setRemaining] = useState(0);

    useEffect(() => {
        const update = () => {
            const end = new Date(phaseEndsAt).getTime();
            const now = Date.now();
            setRemaining(Math.max(0, Math.ceil((end - now) / 1000)));
        };
        update();
        const interval = setInterval(update, 1000);
        return () => clearInterval(interval);
    }, [phaseEndsAt]);

    const minutes = Math.floor(remaining / 60);
    const seconds = remaining % 60;
    const isUrgent = remaining <= 10 && remaining > 0;
    const color = remaining === 0 ? '#94a3b8' : isUrgent ? '#fca5a5' : '#f5c542';
    const bg = remaining === 0 ? 'rgba(100,116,139,0.15)' : isUrgent ? 'rgba(239,68,68,0.15)' : 'rgba(245,197,66,0.12)';
    const border = remaining === 0 ? 'rgba(100,116,139,0.4)' : isUrgent ? 'rgba(239,68,68,0.6)' : 'rgba(245,197,66,0.5)';

    // Heure exacte de fin de phase + durée totale formatée
    const endDate = new Date(phaseEndsAt);
    const endTime = `${endDate.getHours().toString().padStart(2, '0')}:${endDate.getMinutes().toString().padStart(2, '0')}:${endDate.getSeconds().toString().padStart(2, '0')}`;
    const fmtDur = (s?: number | null) => {
        if (!s) return null;
        const m = Math.floor(s / 60);
        const sec = s % 60;
        return m > 0 ? `${m} min ${sec} s` : `${sec} s`;
    };
    const dureeTxt = fmtDur(duration);

    return (
        <div
            className="mc-card"
            style={{
                padding: '0.75rem 1.25rem',
                marginBottom: 0,
                background: bg,
                border: `2px solid ${border}`,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                flexWrap: 'wrap',
                gap: 8,
                height: '100%',
                boxSizing: 'border-box',
            }}
        >
            <span style={{ color: '#e2e8f0', fontWeight: 600, fontSize: '0.9rem' }}>
                {PHASE_LABELS[currentPhase] ?? currentPhase ?? 'Phase en cours'}
                {dureeTxt && <span style={{ color: '#94a3b8', fontWeight: 400, fontSize: '0.78rem', marginLeft: 8 }}>/ {dureeTxt}</span>}
            </span>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
                <span style={{ color: '#64748b', fontSize: '0.72rem' }}>fin à {endTime}</span>
                <span
                    style={{
                        fontSize: '1.4rem',
                        fontWeight: 800,
                        color,
                        fontFamily: 'monospace',
                        letterSpacing: '0.05em',
                    }}
                >
                    {remaining === 0 ? 'FIN' : `${minutes}:${seconds.toString().padStart(2, '0')}`}
                </span>
            </span>
        </div>
    );
}

/** Panneau de vote : joueurs vivants cliquables + compteur de votes. */
function VotePanel({
    players,
    myUserId,
    voteProgress,
    allies,
    onVote,
}: {
    players: RoomPlayer[];
    myUserId?: number | string;
    voteProgress: { received: number; expected: number } | null;
    allies?: Array<{ playerId?: number; name?: string }>;
    onVote: (targetPlayerId?: number) => void;
}) {
    const vivants = players.filter(
        (p) =>
            p.playerId != null &&
            p.status !== 'LEFT' &&
            p.status !== 'REPLACED_BY_BOT' &&
            p.status !== 'EXCLUDED' &&
            String(p.userId) !== String(myUserId)
    );

    return (
        <div className="mc-card" style={{ padding: '0.85rem 1rem', background: 'rgba(69,26,3,0.55)', border: '2px solid rgba(245,197,66,0.55)', width: '100%' }}>
            <h3 style={{ marginTop: 0, marginBottom: '0.5rem', fontSize: '0.95rem', color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                <Vote size={16} /> Vote — exclure
            </h3>
            <p style={{ color: '#cbd5e1', marginTop: 0, marginBottom: '0.6rem', fontSize: '0.8rem' }}>
                Cliquez sur un joueur pour voter son exclusion.
            </p>
            {voteProgress && (
                <div style={{ fontSize: '0.78rem', color: '#fbbf24', marginBottom: '0.6rem', fontWeight: 700 }}>
                    Votes reçus : {voteProgress.received} / {voteProgress.expected}
                    {voteProgress.received >= voteProgress.expected && voteProgress.expected > 0 && (
                        <span style={{ color: '#86efac' }}> — tout le monde a voté, résultat imminent…</span>
                    )}
                </div>
            )}
            <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                {vivants.map((p, i) => {
                    const estAllie = allies?.some((a) => a.playerId != null && a.playerId === p.playerId);
                    return (
                    <button
                        key={p.playerId ?? i}
                        type="button"
                        className="mc-btn-secondary"
                        title={estAllie ? 'Allié traître — voter pour lui est possible mais dangereux !' : 'Voter pour exclure ce joueur'}
                        style={{
                            display: 'flex',
                            justifyContent: 'space-between',
                            alignItems: 'center',
                            textAlign: 'left',
                            padding: '0.35rem 0.6rem',
                            fontSize: '0.85rem',
                        }}
                        onClick={() => onVote(p.playerId)}
                    >
                        <span>
                            {p.pseudo || p.username || 'Joueur'}
                            {estAllie && <span style={{ marginLeft: 8, fontSize: '0.72rem', color: '#fca5a5' }}>🤝 allié</span>}
                        </span>
                        <Vote size={14} color={estAllie ? '#64748b' : '#f5c542'} />
                    </button>
                    );
                })}
            </div>
        </div>
    );
}

/** Résultat du vote : qui est exclu, son rôle révélé, félicitations ou échec. */
function VoteResultCard({ voteResult, players, gameEnded }: { voteResult: any; players: RoomPlayer[]; gameEnded?: boolean }) {
    const exclu = players.find((p) => p.playerId === voteResult?.excludedPlayerId);
    const nomExclu = exclu ? (exclu.pseudo || exclu.username || 'Un joueur') : 'Un joueur';
    const estTraitre = voteResult?.excludedRole === 'TRAITOR';
    const roleExclu = voteResult?.excludedRole
        ? (ROLE_LABELS[voteResult.excludedRole] ?? voteResult.excludedRole)
        : null;
    const round = voteResult?.round;

    // Décompte des voix par joueur (playerId → nb de voix), tri décroissant
    const voixParJoueur = (() => {
        const vc = voteResult?.voteCounts;
        if (!vc || typeof vc !== 'object') return [] as Array<{ pseudo: string; voix: number }>;
        return Object.entries(vc as Record<string, number>)
            .map(([pid, voix]) => {
                const p = players.find((pl) => String(pl.playerId) === String(pid));
                return { pseudo: p ? (p.pseudo || p.username || 'Joueur') : 'Joueur', voix: voix as number };
            })
            .sort((a, b) => b.voix - a.voix);
    })();

    const BlocVoix = voixParJoueur.length > 0 ? (
        <div style={{ margin: '12px 0 0', padding: '0.85rem 1rem', borderRadius: 10, background: 'rgba(15,23,42,0.6)', border: '1px solid rgba(148,163,184,0.3)', fontSize: '0.88rem' }}>
            <div style={{ color: '#f5c542', fontWeight: 700, marginBottom: 8, fontSize: '0.95rem' }}>📊 Voix reçues par joueur</div>
            {voixParJoueur.map((v, i) => (
                <div key={i} style={{ display: 'flex', justifyContent: 'space-between', padding: '4px 0', color: '#e2e8f0', borderBottom: i < voixParJoueur.length - 1 ? '1px solid rgba(148,163,184,0.15)' : 'none' }}>
                    <span>{v.pseudo}</span>
                    <strong style={{ color: '#fbbf24', fontSize: '1rem' }}>{v.voix} voix</strong>
                </div>
            ))}
        </div>
    ) : null;

    if (voteResult?.isTie) {
        return (
            <div
                className="mc-card"
                style={{
                    padding: '1.25rem',
                    marginBottom: '1.15rem',
                    background: 'rgba(30,41,59,0.9)',
                    border: '2px solid rgba(148,163,184,0.5)',
                }}
            >
                <h3 style={{ marginTop: 0, color: '#cbd5e1' }}>Égalité au vote — round {round ?? ''}</h3>
                <p style={{ margin: 0, color: '#cbd5e1', fontSize: '0.95rem' }}>
                    {gameEnded
                        ? 'Personne n\u2019est exclu — la partie s\u2019est terminée.'
                        : <>Personne n&apos;est exclu. Le jeu continue avec une <strong>nouvelle carte</strong> au prochain round.</>}
                </p>
                {BlocVoix}
            </div>
        );
    }

    return (
        <div
            className="mc-card"
            style={{
                padding: '1.25rem',
                marginBottom: '1.15rem',
                background: estTraitre ? 'rgba(20,83,45,0.6)' : 'rgba(127,29,29,0.55)',
                border: `2px solid ${estTraitre ? 'rgba(34,197,94,0.6)' : 'rgba(239,68,68,0.6)'}`,
            }}
        >
            <h3 style={{ marginTop: 0, color: estTraitre ? '#86efac' : '#fca5a5' }}>
                {estTraitre ? '🎉 Félicitations — le traître est démasqué !' : '💔 Échec — innocent exclu à tort'}
                {round ? ` · round ${round}` : ''}
            </h3>
            <p style={{ margin: '0 0 6px', color: '#e2e8f0', fontSize: '0.98rem' }}>
                <strong>{nomExclu}</strong> a été exclu du jeu.
                {roleExclu && (
                    <>
                        {' '}Son rôle était : <strong style={{ color: '#f5c542' }}>{roleExclu}</strong>
                    </>
                )}
            </p>
            <p style={{ margin: 0, color: '#cbd5e1', fontSize: '0.9rem' }}>
                {estTraitre
                    ? 'Les innocents progressent — un traître de moins à trouver !'
                    : 'Les traîtres gagnent du temps — ils sont toujours en jeu.'}
                {!gameEnded && <> Une <strong>nouvelle carte</strong> sera distribuée au prochain round.</>}
                {gameEnded && ' La partie est terminée.'}
            </p>
            {BlocVoix}
        </div>
    );
}

/** Fin de partie : camp vainqueur, rôles révélés, XP gagné + boutons rejouer/quitter. */
function GameEndCard({
    gameEnd,
    onReplay,
    onLeave,
}: {
    gameEnd: any;
    onReplay?: () => void;
    onLeave?: () => void;
}) {
    const navigate = useNavigate();
    // Escape Room : winnerSide = COLLECTIF + gameResult = ESCAPED/FAILED/TIME_OUT
    const estCollectif = gameEnd?.winnerSide === 'COLLECTIF' || gameEnd?.game === 'ESCAPE_ROOM';
    const evasionReussie = estCollectif && gameEnd?.gameResult === 'ESCAPED';
    const vainqueur = estCollectif
        ? (evasionReussie ? 'Votre équipe' : 'Personne')
        : gameEnd?.winnerSide === 'TRAITORS' || gameEnd?.winnerSide === 'TRAITOR'
            ? 'Les Traîtres'
            : gameEnd?.winnerSide === 'INNOCENTS' || gameEnd?.winnerSide === 'CITIZENS'
                ? 'Les Innocents'
                : (gameEnd?.winnerSide ?? 'Partie terminée');

    return (
        <div
            className="mc-card"
            style={{
                padding: '1.5rem',
                marginBottom: '1.15rem',
                background: 'linear-gradient(135deg, rgba(245,197,66,0.18), rgba(9,14,30,0.95))',
                border: '2px solid rgba(245,197,66,0.6)',
                textAlign: 'center',
            }}
        >
            <h2 style={{ margin: '0 0 0.35rem', color: estCollectif ? (evasionReussie ? '#4ade80' : '#f87171') : '#f5c542' }}>
                {estCollectif ? (
                    evasionReussie ? '🎉 Évasion réussie — GAGNÉ !' : '❌ Évasion échouée'
                ) : (
                    '🏁 Partie terminée'
                )}
            </h2>
            <p style={{ margin: '0 0 0.5rem', color: '#e2e8f0', fontSize: '1.05rem' }}>
                {estCollectif ? (
                    evasionReussie ? (
                        <strong style={{ color: '#4ade80' }}>Votre équipe s&apos;est échappée avant la fin du temps !</strong>
                    ) : (
                        <strong style={{ color: '#f87171' }}>Le temps est écoulé ou trop d&apos;énigmes ont été sautées.</strong>
                    )
                ) : (
                    <strong style={{ color: '#4ade80' }}>{vainqueur} gagnent !</strong>
                )}
            </p>
            <p style={{ margin: '0 0 0.75rem', color: '#94a3b8', fontSize: '0.85rem' }}>
                La partie est finie — choisis ce que tu veux faire :
            </p>
            {/* Classement individuel retiré pour les jeux collectifs (Traître, Escape Room). */}
            {/* Avis de fin de partie : note 1-5 + commentaire (BK-18). */}
            <GameFeedback sessionId={gameEnd?.sessionId} />
            {(onReplay || onLeave) && (
                <div style={{ display: 'flex', gap: 10, justifyContent: 'center', marginTop: '1.1rem', flexWrap: 'wrap' }}>
                    {onReplay && (
                        <button
                            type="button"
                            className="mc-btn"
                            onClick={onReplay}
                            style={{ background: 'linear-gradient(135deg, #22c55e, #16a34a)' }}
                        >
                            Rejouer une partie
                        </button>
                    )}
                    {onLeave && (
                        <button type="button" className="mc-btn-secondary" onClick={onLeave}>
                            Quitter la salle
                        </button>
                    )}
                    {estCollectif ? (
                        <button
                            type="button"
                            className="mc-btn-secondary"
                            onClick={() => { onLeave?.(); navigate('/city'); }}
                        >
                            Retour à la ville
                        </button>
                    ) : (
                        <button
                            type="button"
                            className="mc-btn"
                            style={{ background: 'linear-gradient(135deg, #8b5cf6, #6d28d9)' }}
                            onClick={() => { onLeave?.(); navigate('/multi/ESCAPE_ROOM'); }}
                        >
                            Niveau suivant : Escape Room
                        </button>
                    )}
                </div>
            )}
        </div>
    );
}

/** Avis de fin de partie : note 1-5 étoiles + commentaire optionnel.
 *  POST /api/feedback { sessionId, rating, comment } — un seul avis par joueur. */
function GameFeedback({ sessionId }: { sessionId?: number | string | null }) {
    const [rating, setRating] = useState(0);
    const [comment, setComment] = useState('');
    const [sending, setSending] = useState(false);
    const [done, setDone] = useState(false);

    // Pas de sessionId (ancienne salle / payload sans id) → on n'affiche rien.
    if (sessionId == null) return null;

    const submit = async () => {
        if (rating < 1) {
            toast.error('Choisis une note de 1 à 5 étoiles');
            return;
        }
        setSending(true);
        try {
            await apiFetch('/feedback', {
                method: 'POST',
                body: JSON.stringify({ sessionId: Number(sessionId), rating, comment: comment.trim() || undefined }),
            });
            setDone(true);
            toast.success('Merci pour ton avis !');
        } catch (err) {
            if (err instanceof ApiError && err.status === 409) {
                setDone(true); // avis déjà donné — on cache le formulaire
            } else {
                toast.error(err instanceof ApiError ? err.message : 'Envoi de l\'avis impossible');
            }
        } finally {
            setSending(false);
        }
    };

    if (done) {
        return (
            <p style={{ margin: '1rem 0 0', color: '#86efac', fontSize: '0.9rem' }}>
                ⭐ Merci, ton avis a été enregistré.
            </p>
        );
    }

    return (
        <div
            style={{
                marginTop: '1.1rem',
                padding: '0.9rem 1rem',
                borderRadius: 12,
                background: 'rgba(15,23,42,0.75)',
                border: '1px solid rgba(245,197,66,0.35)',
                maxWidth: 460,
                marginLeft: 'auto',
                marginRight: 'auto',
            }}
        >
            <div style={{ color: '#f5c542', fontWeight: 700, fontSize: '0.95rem', marginBottom: 8 }}>
                ⭐ Évalue cette partie
            </div>
            <div style={{ display: 'flex', gap: 6, justifyContent: 'center', marginBottom: 8 }}>
                {[1, 2, 3, 4, 5].map((n) => (
                    <button
                        key={n}
                        type="button"
                        onClick={() => setRating(n)}
                        aria-label={`${n} étoile${n > 1 ? 's' : ''}`}
                        style={{
                            background: 'none',
                            border: 'none',
                            cursor: 'pointer',
                            padding: 2,
                            color: n <= rating ? '#f5c542' : '#475569',
                            transition: 'color .15s, transform .15s',
                            transform: n <= rating ? 'scale(1.15)' : 'scale(1)',
                        }}
                    >
                        <Star size={26} fill={n <= rating ? '#f5c542' : 'none'} />
                    </button>
                ))}
            </div>
            <textarea
                className="mc-input"
                rows={2}
                maxLength={500}
                placeholder="Un commentaire ? (optionnel, max 500 caractères)"
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                style={{ width: '100%', resize: 'vertical', marginBottom: 8 }}
            />
            <div style={{ display: 'flex', gap: 8 }}>
                <button
                    type="button"
                    className="mc-btn"
                    disabled={sending || rating < 1}
                    onClick={submit}
                    style={{ flex: 1 }}
                >
                    {sending ? 'Envoi...' : 'Envoyer mon avis'}
                </button>
                {/* Passer : l'avis est facultatif — on peut enchaîner direct. */}
                <button
                    type="button"
                    className="mc-btn-secondary"
                    disabled={sending}
                    onClick={() => setDone(true)}
                >
                    Passer
                </button>
            </div>
        </div>
    );
}

/** Carte commune du Sceau : objet secret + bouton révéler publiquement. */
function CarteMission({
    objet,
    revealed,
    onReveal,
}: {
    objet: { emoji?: string; nom?: string };
    revealed: boolean;
    onReveal: () => void;
}) {
    return (
        <div style={{ perspective: 800, marginTop: 12 }}>
            <div
                style={{
                    position: 'relative',
                    maxWidth: 230,
                    margin: '0 auto',
                    borderRadius: 14,
                    padding: '14px 12px 12px',
                    background: revealed
                        ? 'linear-gradient(160deg, #1e3a5f 0%, #0f172a 55%, #1e293b 100%)'
                        : 'linear-gradient(160deg, #312e81 0%, #1e1b4b 55%, #0f172a 100%)',
                    border: `2px solid ${revealed ? 'rgba(34,211,238,0.55)' : 'rgba(129,140,248,0.55)'}`,
                    boxShadow: revealed
                        ? '0 0 18px rgba(34,211,238,0.25), inset 0 0 24px rgba(34,211,238,0.08)'
                        : '0 0 18px rgba(129,140,248,0.25), inset 0 0 24px rgba(129,140,248,0.10)',
                    textAlign: 'center',
                    overflow: 'hidden',
                }}
            >
                {/* coins dorés décoratifs */}
                {['top', 'right', 'bottom', 'left'].map((pos) => (
                    <span
                        key={pos}
                        style={{
                            position: 'absolute',
                            [pos]: 6,
                            width: 8,
                            height: 8,
                            borderRadius: '50%',
                            background: 'radial-gradient(circle at 35% 35%, #fde68a, #b45309)',
                            opacity: 0.9,
                        }}
                    />
                ))}
                <div
                    style={{
                        fontSize: '0.62rem',
                        letterSpacing: '0.18em',
                        color: revealed ? '#67e8f9' : '#a5b4fc',
                        fontWeight: 800,
                        marginBottom: 6,
                    }}
                >
                    {revealed ? '✦ CARTE RÉVÉLÉE ✦' : '✦ CARTE DU SCEAU ✦'}
                </div>
                <div
                    style={{
                        width: 108,
                        height: 108,
                        margin: '2px auto 8px',
                        borderRadius: '50%',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontSize: '3.4rem',
                        background: 'radial-gradient(circle at 30% 30%, rgba(255,255,255,0.14), rgba(0,0,0,0.35))',
                        border: '2px solid rgba(245,197,66,0.5)',
                        boxShadow: 'inset 0 0 18px rgba(0,0,0,0.4)',
                    }}
                >
                    {objet.emoji}
                </div>
                <div style={{ fontSize: '1.05rem', fontWeight: 800, color: '#f8fafc', letterSpacing: '0.02em' }}>
                    {objet.nom}
                </div>
                <div style={{ fontSize: '0.72rem', color: revealed ? '#a5f3fc' : '#c7d2fe', marginTop: 2 }}>
                    {revealed ? 'Visible par toute la salle' : 'Carte commune du Sceau'}
                </div>
                {!revealed && (
                    <div style={{ fontSize: '0.68rem', color: '#94a3b8', margin: '6px 0 8px' }}>
                        Donnez UN mot lié au débat, sans la nommer
                    </div>
                )}
                {revealed ? (
                    <div style={{ fontSize: '0.8rem', color: '#67e8f9', fontWeight: 700 }}>
                        ✅ Innocence prouvée publiquement
                    </div>
                ) : (
                    <button
                        type="button"
                        className="mc-btn-secondary"
                        style={{ fontSize: '0.78rem', padding: '0.4rem 0.9rem' }}
                        onClick={onReveal}
                        title="Montre la carte à toute la salle — prouve que tu es innocent, mais le traître apprend l'objet !"
                    >
                        🃏 Révéler ma carte au groupe
                    </button>
                )}
            </div>
        </div>
    );
}
