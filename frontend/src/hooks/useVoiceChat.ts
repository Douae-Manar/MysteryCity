import { useCallback, useEffect, useRef, useState } from 'react';

interface SignalPayload {
    kind: 'offer' | 'answer';
    sdp: RTCSessionDescriptionInit;
}

const ICE_SERVERS: RTCIceServer[] = [
    { urls: 'stun:stun.l.google.com:19302' },
];
const ICE_GATHER_TIMEOUT_MS = 4000;

export interface VoiceChatState {
    active: boolean;
    muted: boolean;
    peers: number;
    remoteStreams: Map<number, MediaStream>;
    error: string | null;
}

export function useVoiceChat(
    send: (payload: Record<string, unknown>) => void,
    myUserId: number | null,
    enabled: boolean,
    roomKey?: string | null
) {
    const [state, setState] = useState<VoiceChatState>({
        active: false,
        muted: false,
        peers: 0,
        remoteStreams: new Map(),
        error: null,
    });

    const pcsRef = useRef<Map<number, RTCPeerConnection>>(new Map());
    const localStreamRef = useRef<MediaStream | null>(null);
    const candidatesRef = useRef<Map<number, RTCIceCandidateInit[]>>(new Map());
    const makingOfferRef = useRef<Set<number>>(new Set());
    const activeRef = useRef(false);
    const mutedRef = useRef(false);
    const myIdRef = useRef<number | null>(myUserId);
    const sendRef = useRef(send);
    const enabledRef = useRef(enabled);

    myIdRef.current = myUserId;
    sendRef.current = send;
    enabledRef.current = enabled;
    activeRef.current = state.active;
    mutedRef.current = state.muted;

    const setRemoteStream = useCallback((userId: number, stream: MediaStream | null) => {
        setState((prev) => {
            const next = new Map(prev.remoteStreams);
            if (stream) next.set(userId, stream);
            else next.delete(userId);
            return { ...prev, remoteStreams: next, peers: next.size };
        });
    }, []);

    const closePeer = useCallback((userId: number) => {
        const pc = pcsRef.current.get(userId);
        if (pc) {
            try { pc.close(); } catch {  }
            pcsRef.current.delete(userId);
        }
        candidatesRef.current.delete(userId);
        makingOfferRef.current.delete(userId);
        setRemoteStream(userId, null);
    }, [setRemoteStream]);

    const closeAllPeers = useCallback(() => {
        [...pcsRef.current.keys()].forEach(closePeer);
    }, [closePeer]);

    const sendSignal = useCallback((targetUserId: number, data: SignalPayload) => {
        sendRef.current({
            type: 'voice_signal',
            targetUserId,
            data: { kind: data.kind, sdp: data.sdp },
        });
    }, []);

    const waitGathering = useCallback((pc: RTCPeerConnection): Promise<void> => {
        if (pc.iceGatheringState === 'complete') return Promise.resolve();
        return new Promise((resolve) => {
            const timer = window.setTimeout(() => {
                pc.removeEventListener('icegatheringstatechange', onChange);
                resolve();
            }, ICE_GATHER_TIMEOUT_MS);
            const onChange = () => {
                if (pc.iceGatheringState === 'complete') {
                    window.clearTimeout(timer);
                    pc.removeEventListener('icegatheringstatechange', onChange);
                    resolve();
                }
            };
            pc.addEventListener('icegatheringstatechange', onChange);
        });
    }, []);

    const ensurePeer = useCallback((peerId: number) => {
        if (!enabledRef.current || myIdRef.current == null || peerId === myIdRef.current) return;
        if (pcsRef.current.has(peerId)) return;

        const pc = new RTCPeerConnection({ iceServers: ICE_SERVERS });
        pcsRef.current.set(peerId, pc);

        const local = localStreamRef.current;
        if (local) {
            local.getTracks().forEach((t) => pc.addTrack(t, local));
        }

        pc.ontrack = (ev) => {
            const stream = ev.streams[0] ?? new MediaStream([ev.track]);
            setRemoteStream(peerId, stream);
        };
        pc.onconnectionstatechange = () => {
            if (pc.connectionState === 'failed' || pc.connectionState === 'closed') {
                // On recréera la connexion si le pair renvoie un signal
                pcsRef.current.delete(peerId);
                setRemoteStream(peerId, null);
            }
        };

        // L'initiateur déterministe : le plus petit userId crée l'offre.
        const myId = myIdRef.current;
        if (myId != null && myId < peerId && !makingOfferRef.current.has(peerId)) {
            makingOfferRef.current.add(peerId);
            (async () => {
                try {
                    const offer = await pc.createOffer();
                    await pc.setLocalDescription(offer);
                    await waitGathering(pc);
                    if (pcsRef.current.get(peerId) === pc && pc.localDescription) {
                        sendSignal(peerId, { kind: 'offer', sdp: pc.localDescription.toJSON() });
                    }
                } catch {
                    // Navigateur occupé / pair parti — on réessaiera au prochain signal
                } finally {
                    makingOfferRef.current.delete(peerId);
                }
            })();
        }
    }, [sendSignal, setRemoteStream, waitGathering]);

    const handleSignal = useCallback(async (fromUserId: number, data: SignalPayload) => {
        if (!enabledRef.current || myIdRef.current == null) return;
        ensurePeer(fromUserId);
        const pc = pcsRef.current.get(fromUserId);
        if (!pc) return;

        try {
            if (data.kind === 'offer') {
                const glare = makingOfferRef.current.has(fromUserId)
                    && pc.signalingState !== 'stable';
                if (glare) {
                    try { await pc.setLocalDescription({ type: 'rollback' } as RTCSessionDescriptionInit); }
                    catch {  }
                }
                await pc.setRemoteDescription(data.sdp);
                const answer = await pc.createAnswer();
                await pc.setLocalDescription(answer);
                await waitGathering(pc);
                if (pcsRef.current.get(fromUserId) === pc && pc.localDescription) {
                    sendSignal(fromUserId, { kind: 'answer', sdp: pc.localDescription.toJSON() });
                }
            } else if (data.kind === 'answer') {
                await pc.setRemoteDescription(data.sdp);
            }
        } catch {
            // Signal obsolète (pair reconnecté) — ignoré
        }
    }, [ensurePeer, sendSignal, waitGathering]);

    const join = useCallback(async () => {
        if (!enabledRef.current || myIdRef.current == null || activeRef.current) return;
        try {
            const stream = await navigator.mediaDevices.getUserMedia({
                audio: { echoCancellation: true, noiseSuppression: true, autoGainControl: true },
            });
            localStreamRef.current = stream;
            if (mutedRef.current) {
                stream.getAudioTracks().forEach((t) => { t.enabled = false; });
            }
            setState((p) => ({ ...p, active: true, error: null }));
            sendRef.current({ type: 'voice_join' });
        } catch (err) {
            const name = err instanceof DOMException ? err.name : '';
            let message = 'Microphone inaccessible — vérifiez l’autorisation du navigateur.';
            if (!window.isSecureContext || !navigator.mediaDevices) {
                message = 'Chat vocal indisponible : le navigateur exige HTTPS '
                    + '(ou localhost). Ouvrez le site en HTTPS ou en local.';
            } else if (name === 'NotAllowedError' || name === 'PermissionDeniedError'
                    || name === 'SecurityError') {
                message = 'Accès au microphone refusé — cliquez sur le cadenas '
                    + '🔒 à côté de l’URL et autorisez le microphone.';
            } else if (name === 'NotFoundError' || name === 'DevicesNotFoundError'
                    || name === 'OverconstrainedError') {
                message = 'Aucun microphone détecté sur cet appareil.';
            } else if (name === 'NotReadableError' || name === 'TrackStartError') {
                message = 'Microphone occupé par une autre application — fermez-la et réessayez.';
            }
            setState((p) => ({ ...p, error: message }));
        }
    }, []);

    const leave = useCallback(() => {
        if (activeRef.current) {
            sendRef.current({ type: 'voice_leave' });
        }
        localStreamRef.current?.getTracks().forEach((t) => t.stop());
        localStreamRef.current = null;
        closeAllPeers();
        setState((p) => ({ ...p, active: false, muted: false, peers: 0, remoteStreams: new Map() }));
    }, [closeAllPeers]);

    const toggleMute = useCallback(() => {
        setState((p) => {
            const next = !p.muted;
            mutedRef.current = next;
            localStreamRef.current?.getAudioTracks().forEach((t) => { t.enabled = !next; });
            return { ...p, muted: next };
        });
    }, []);

    const handleMessage = useCallback((msg: any): boolean => {
        if (!msg || typeof msg !== 'object') return false;
        const type = msg.type;

        if (type === 'voice_state') {
            // Resync : pairs déjà dans le canal (reconnexion WS)
            const peers: number[] = Array.isArray(msg.peers) ? msg.peers : [];
            if (activeRef.current) {
                peers.forEach((pid) => {
                    if (typeof pid === 'number') ensurePeer(pid);
                });
            }
            return true;
        }
        if (type === 'voice_peer_joined') {
            const uid = Number(msg.userId);
            if (activeRef.current && Number.isFinite(uid)) ensurePeer(uid);
            return true;
        }
        if (type === 'voice_peer_left') {
            const uid = Number(msg.userId);
            if (Number.isFinite(uid)) closePeer(uid);
            return true;
        }
        if (type === 'voice_signal') {
            const from = Number(msg.fromUserId);
            const data = msg.data as SignalPayload | undefined;
            if (Number.isFinite(from) && data && (data.kind === 'offer' || data.kind === 'answer') && data.sdp) {
                void handleSignal(from, data);
            }
            return true;
        }
        if (type === 'room_state' && activeRef.current) {
            sendRef.current({ type: 'voice_join' });
            const voicePeers: unknown[] = Array.isArray(msg.voicePeers) ? msg.voicePeers : [];
            voicePeers.forEach((pid) => {
                const n = Number(pid);
                if (Number.isFinite(n)) ensurePeer(n);
            });
            return false; // room_state aussi traité par l'appelant
        }
        return false;
    }, [closePeer, ensurePeer, handleSignal]);

    // Nettoyage au démontage / changement de salon
    useEffect(() => {
        return () => {
            if (activeRef.current) {
                try { sendRef.current({ type: 'voice_leave' }); } catch {  }
            }
            localStreamRef.current?.getTracks().forEach((t) => t.stop());
            [...pcsRef.current.keys()].forEach((id) => {
                try { pcsRef.current.get(id)?.close(); } catch {  }
            });
            pcsRef.current.clear();
        };
    }, []);

    // Si l'accès est révoqué (invité, changement de compte) → on coupe
    useEffect(() => {
        if (!enabled && activeRef.current) leave();
    }, [enabled, leave]);

    // Changement de salon → on quitte le canal vocal de l'ancienne room
    const prevRoomRef = useRef<string | null | undefined>(roomKey);
    useEffect(() => {
        if (prevRoomRef.current !== roomKey) {
            prevRoomRef.current = roomKey;
            if (activeRef.current) leave();
        }
    }, [roomKey, leave]);

    return { ...state, join, leave, toggleMute, handleMessage };
}
