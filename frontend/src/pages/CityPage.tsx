import { Component, Suspense, useEffect, useRef, useState, type ReactNode, type RefObject } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Lock, CheckCircle2, Play, Sparkles, Box, Eye, X } from 'lucide-react';
import { Canvas, useFrame, useLoader } from '@react-three/fiber';
import { OrbitControls, Html, Billboard } from '@react-three/drei';
import * as THREE from 'three';
import { apiFetch } from '../api/client';
import { useAuth } from '../context/AuthContext';

interface CityLocationItem {
    name?: string;
    title?: string;
    location?: string;
    gameType?: string;
    unlocked?: boolean;
    completed?: boolean;
    status?: 'LOCKED' | 'AVAILABLE' | 'COMPLETED' | string;
    route?: string;
}

interface ZoneConfig {
    key: string;
    label: string;
    gameLabel: string;
    description: string;
    level: number;
    image: string;
    buildingImage: string;
    route: string;
    pos: [number, number, number];
    color: string;
}

const AVATAR_OPTIONS = [
    { id: 'avatar_01', label: 'Aventurier', src: '/avatar_01.png', color: '#38bdf8' },
    { id: 'avatar_02', label: 'Explorateur', src: '/avatar_02.png', color: '#f5c542' },
    { id: 'avatar_03', label: 'Érudite', src: '/avatar_03.png', color: '#a78bfa' },
    { id: 'avatar_04', label: 'Détective', src: '/avatar_04.png', color: '#22c55e' },
    { id: 'avatar_05', label: 'Scientifique', src: '/avatar_05.png', color: '#f97316' },
    { id: 'avatar_06', label: 'Stratège', src: '/avatar_06.png', color: '#ef4444' },
];

const DEFAULT_ZONES: ZoneConfig[] = [
    {
        key: 'QUIZ',
        label: 'Bibliothèque',
        gameLabel: 'Quiz libre & IA',
        description: 'Réponds à des questions de culture générale, de sciences et plus encore. Des quiz générés par IA s\u2019adaptent à ton niveau pour te faire progresser.',
        level: 1,
        image: '/04_fond_room_bibliotheque_globe.png',
        buildingImage: '/03_bibliotheque.png',
        route: '/solo/quiz',
        pos: [-7.0, 0, -3.5],
        color: '#38bdf8',
    },
    {
        key: 'MEMORY',
        label: 'Forêt',
        gameLabel: 'Memory',
        description: 'Retourne les cartes deux par deux et retrouve toutes les paires le plus vite possible. Chaque plateau est unique.',
        level: 1,
        image: '/06_fond_foret.png',
        buildingImage: '/04_foret.png',
        route: '/solo/memory',
        pos: [-2.4, 0, -5.0],
        color: '#22c55e',
    },
    {
        key: 'LOGIC',
        label: 'Laboratoire',
        gameLabel: 'Objets Cachés et Puzzle',
        description: 'Retrouve les objets cachés dans le laboratoire puis reconstitue le puzzle de mémoire avant la fin du temps.',
        level: 1,
        image: '/05_fond_laboratoire.png',
        buildingImage: '/05_laboratoire.png',
        route: '/solo/enigmes',
        pos: [2.4, 0, -5.0],
        color: '#f59e0b',
    },
    {
        key: 'ARENA',
        label: 'Arène',
        gameLabel: 'Quiz chronométré',
        description: '30 secondes de frénésie : touchez les boucliers et cristaux, évitez les pièges. Un test de réflexes pur !',
        level: 1,
        image: '/07_fond_arene.png',
        buildingImage: '/06_arene.png',
        route: '/solo/arena',
        pos: [7.0, 0, -3.5],
        color: '#f97316',
    },
    {
        key: 'TRAITOR',
        label: 'Place du Traître',
        gameLabel: 'Le Traître (raisonnement)',
        description: 'Multijoueur : un traître parmi vous, des indices à déduire, des votes et des tours de discussion en temps réel.',
        level: 2,
        image: '/03_carte_ville_sans_etiquettes.png',
        buildingImage: '/01_ville_fantasy_vue_generale.png',
        route: '/multi/TRAITOR',
        pos: [-3.8, 0, 3.6],
        color: '#ef4444',
    },
    {
        key: 'ESCAPE_ROOM',
        label: 'Escape Room',
        gameLabel: 'Coopération (communication)',
        description: 'Multijoueur coopératif : résolvez ensemble des énigmes et indices pour vous échapper de la salle avant la fin du temps.',
        level: 3,
        image: '/08_fond_escape_room.png',
        buildingImage: '/07_escape_room.png',
        route: '/multi/ESCAPE_ROOM',
        pos: [3.8, 0, 3.6],
        color: '#8b5cf6',
    },
];

function BuildingSprite({
                            zone,
                            status,
                            onSelect,
                            labelPortalRef,
                        }: {
    zone: ZoneConfig;
    status: string;
    onSelect: (zone: ZoneConfig, status: string) => void;
    labelPortalRef?: RefObject<HTMLDivElement | null>;
}) {
    const texture = useLoader(THREE.TextureLoader, zone.buildingImage);
    const isLocked = status === 'LOCKED';
    const isCompleted = status === 'COMPLETED';
    const labelRef = useRef<HTMLDivElement | null>(null);
    const nudgeRef = useRef(0);
    const [nudge, setNudge] = useState(0);

    // Garde-fou : les bâtiments sur les bords (Bibliothèque, Arène…) ont
    // leur étiquette Html coupée par le bord du conteneur 3D — on la
    // décale horizontalement pour qu'elle reste entièrement visible.
    // L'élément Html peut monter après le render : on revérifie en continu.
    useEffect(() => {
        let raf = 0;
        const adjust = () => {
            const el = labelRef.current;
            if (!el) return;
            const card = el.closest('.mc-card');
            if (!(card instanceof HTMLElement)) return;
            const r = el.getBoundingClientRect();
            const c = card.getBoundingClientRect();
            if (r.width === 0) return;
            const pad = 12;
            // Position « naturelle » = rect actuel moins le décalage déjà appliqué
            const natLeft = r.left - nudgeRef.current;
            const natRight = r.right - nudgeRef.current;
            let dx = 0;
            if (natLeft < c.left + pad) dx = c.left + pad - natLeft;
            if (natRight + dx > c.right - pad) dx = c.right - pad - natRight;
            if (Math.abs(dx - nudgeRef.current) > 0.5) {
                nudgeRef.current = dx;
                setNudge(dx);
            }
        };
        const schedule = () => {
            cancelAnimationFrame(raf);
            raf = requestAnimationFrame(adjust);
        };
        schedule();
        // Le Html bouge à chaque orbite de caméra : revérification périodique.
        const iv = window.setInterval(adjust, 400);
        window.addEventListener('resize', schedule);
        return () => {
            cancelAnimationFrame(raf);
            window.clearInterval(iv);
            window.removeEventListener('resize', schedule);
        };
    }, []);

    return (
        <group
            position={zone.pos}
            onClick={(e) => {
                e.stopPropagation();
                onSelect(zone, status);
            }}
        >
            <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0.03, 0]}>
                <circleGeometry args={[1.95, 32]} />
                <meshStandardMaterial
                    color={isCompleted ? '#22c55e' : isLocked ? '#334155' : zone.color}
                    transparent
                    opacity={0.45}
                />
            </mesh>
            <Billboard position={[0, 2.05, 0]}>
                <mesh>
                    <planeGeometry args={[3.4, 3.4]} />
                    <meshBasicMaterial
                        map={texture}
                        transparent
                        alphaTest={0.05}
                        color={isLocked ? '#64748b' : '#ffffff'}
                    />
                </mesh>
            </Billboard>
            {/* Html sans Billboard : le portal DOM de drei se remonte
                mal après une navigation SPA (StrictMode) — une étiquette
                disparaissait au retour sur la ville. */}
            <Html portal={labelPortalRef as RefObject<HTMLElement> | undefined} position={[0, 4.4, 0]} center zIndexRange={[10, 0]} style={{ pointerEvents: 'none' }}>
                    <div
                        ref={labelRef}
                        style={{
                            fontFamily: 'system-ui, -apple-system, sans-serif',
                            fontWeight: 800,
                            fontSize: '0.95rem',
                            letterSpacing: '0.02em',
                            color: isCompleted ? '#4ade80' : isLocked ? '#94a3b8' : '#f5c542',
                            textShadow: '0 1px 4px rgba(0,0,0,0.95), 0 0 8px rgba(0,0,0,0.6)',
                            whiteSpace: 'nowrap',
                            transform: `translate(${nudge}px, -50%)`,
                            userSelect: 'none',
                        }}
                    >
                        {`${isLocked ? '🔒 ' : isCompleted ? '✔ ' : ''}${zone.label}`}
                    </div>
            </Html>
        </group>
    );
}

function AvatarSpriteWalker({
                                targetPos,
                                avatarSrc,
                                avatarColor,
                                onArrive,
                            }: {
    targetPos: [number, number, number] | null;
    avatarSrc: string;
    avatarColor: string;
    onArrive: () => void;
}) {
    const texture = useLoader(THREE.TextureLoader, avatarSrc);
    const groupRef = useRef<THREE.Group>(null);
    const keysRef = useRef<Record<string, boolean>>({});
    const arrivedRef = useRef(false);

    useEffect(() => {
        arrivedRef.current = false;
    }, [targetPos]);

    useEffect(() => {
        const onDown = (e: KeyboardEvent) => {
            keysRef.current[e.key.toLowerCase()] = true;
        };
        const onUp = (e: KeyboardEvent) => {
            keysRef.current[e.key.toLowerCase()] = false;
        };
        window.addEventListener('keydown', onDown);
        window.addEventListener('keyup', onUp);
        return () => {
            window.removeEventListener('keydown', onDown);
            window.removeEventListener('keyup', onUp);
        };
    }, []);

    useFrame((_, delta) => {
        const g = groupRef.current;
        if (!g) return;

        const speed = 5.8 * Math.min(delta, 0.05);
        let dx = 0;
        let dz = 0;
        const k = keysRef.current;
        if (k['arrowleft'] || k['q'] || k['a']) dx -= 1;
        if (k['arrowright'] || k['d']) dx += 1;
        if (k['arrowup'] || k['z'] || k['w']) dz -= 1;
        if (k['arrowdown'] || k['s']) dz += 1;

        if (dx !== 0 || dz !== 0) {
            const len = Math.hypot(dx, dz);
            g.position.x = THREE.MathUtils.clamp(g.position.x + (dx / len) * speed, -9.8, 9.8);
            g.position.z = THREE.MathUtils.clamp(g.position.z + (dz / len) * speed, -7.8, 7.8);
            return;
        }

        if (targetPos && !arrivedRef.current) {
            const destX = targetPos[0];
            const destZ = targetPos[2] + 2.2;
            const vx = destX - g.position.x;
            const vz = destZ - g.position.z;
            const dist = Math.hypot(vx, vz);
            if (dist < 0.45) {
                arrivedRef.current = true;
                onArrive();
            } else {
                g.position.x += (vx / dist) * speed;
                g.position.z += (vz / dist) * speed;
            }
        }
    });

    return (
        <group ref={groupRef} position={[0, 0, 0.5]}>
            <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0.04, 0]}>
                <ringGeometry args={[0.55, 0.85, 32]} />
                <meshBasicMaterial color={avatarColor} />
            </mesh>
            <Billboard position={[0, 1.45, 0]}>
                <mesh>
                    <planeGeometry args={[1.95, 2.3]} />
                    <meshBasicMaterial map={texture} transparent alphaTest={0.05} />
                </mesh>
            </Billboard>
        </group>
    );
}

function GroundPlane() {
    const mapTexture = useLoader(THREE.TextureLoader, '/03_carte_ville_sans_etiquettes.png');
    return (
        <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0, 0]} receiveShadow>
            <planeGeometry args={[26, 20]} />
            <meshStandardMaterial map={mapTexture} roughness={0.9} />
        </mesh>
    );
}

class SceneErrorBoundary extends Component<{ children: ReactNode }, { error: Error | null }> {
    state = { error: null as Error | null };

    static getDerivedStateFromError(error: Error) {
        return { error };
    }

    render() {
        if (this.state.error) {
            return (
                <div
                    style={{
                        height: '100%',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                        gap: 10,
                        color: '#fca5a5',
                        padding: 16,
                        textAlign: 'center',
                    }}
                >
                    <div style={{ fontWeight: 700 }}>Scène 3D indisponible</div>
                    <div style={{ fontSize: '0.85rem', color: '#f87171' }}>{this.state.error.message}</div>
                    <button
                        type="button"
                        className="mc-btn-secondary"
                        onClick={() => this.setState({ error: null })}
                    >
                        Réessayer
                    </button>
                </div>
            );
        }
        return this.props.children;
    }
}

function City3DScene({
                         zones,
                         resolveStatus,
                         avatarSrc,
                         avatarColor,
                         targetPos,
                         onBuildingClick,
                         onArriveTarget,
                         labelPortalRef,
                     }: {
    zones: ZoneConfig[];
    resolveStatus: (key: string) => string;
    avatarSrc: string;
    avatarColor: string;
    targetPos: [number, number, number] | null;
    onBuildingClick: (zone: ZoneConfig, status: string) => void;
    onArriveTarget: () => void;
    labelPortalRef?: RefObject<HTMLDivElement | null>;
}) {
    return (
        <Canvas camera={{ position: [0, 12.5, 18.5], fov: 46 }}>
            <color attach="background" args={['#091024']} />
            <fog attach="fog" args={['#091024', 20, 44]} />
            <ambientLight intensity={1.05} />
            <directionalLight position={[10, 18, 12]} intensity={1.15} color="#fff7d6" />

            <GroundPlane />

            {zones.map((zone) => (
                <BuildingSprite
                    key={zone.key}
                    zone={zone}
                    status={resolveStatus(zone.key)}
                    onSelect={onBuildingClick}
                    labelPortalRef={labelPortalRef}
                />
            ))}

            <AvatarSpriteWalker
                targetPos={targetPos}
                avatarSrc={avatarSrc}
                avatarColor={avatarColor}
                onArrive={onArriveTarget}
            />

            <OrbitControls enablePan={false} maxPolarAngle={Math.PI / 2.35} minDistance={8} maxDistance={24} />
        </Canvas>
    );
}

export function CityPage() {
    const { user, isGuest } = useAuth();
    const navigate = useNavigate();
    const [cityItems, setCityItems] = useState<CityLocationItem[]>([]);
    const [show3D, setShow3D] = useState<boolean>(!(user?.lightMode ?? false));
    const [selectedAvatarId, setSelectedAvatarId] = useState<string>(
        () => localStorage.getItem('mc_avatar_id') || AVATAR_OPTIONS[0].id
    );
    const [pendingZone, setPendingZone] = useState<ZoneConfig | null>(null);
    const [guestZone, setGuestZone] = useState<ZoneConfig | null>(null);
    // Couche stable pour les étiquettes Html 3D : hors du Suspense, elle
    // n'est jamais remplacée — évite qu'un portal drei se monte dans un
    // sous-arbre recréé et qu'une étiquette disparaisse au retour.
    const labelLayerRef = useRef<HTMLDivElement | null>(null);

    useEffect(() => {
        setShow3D(!(user?.lightMode ?? false));
    }, [user?.lightMode]);

    useEffect(() => {
        if (isGuest) return;
        apiFetch<any>('/city')
            .then((res) => {
                const list: CityLocationItem[] = [];
                if (Array.isArray(res)) {
                    list.push(...res);
                } else if (res?.levels) {
                    Object.values(res.levels).forEach((lvl: any) => {
                        if (Array.isArray(lvl?.locations)) {
                            list.push(...lvl.locations);
                        } else if (lvl?.game) {
                            // Niveaux 2 & 3 (Traître, Escape Room) : pas de
                            // tableau locations — on synthétise un item pour
                            // que resolveStatus voie leur vrai statut.
                            const key = String(lvl.game).toUpperCase().includes('TRA')
                                ? 'TRAITOR' : 'ESCAPE_ROOM';
                            list.push({
                                gameType: key,
                                location: key,
                                name: lvl.game,
                                status: lvl.status,
                                completed: lvl.completed,
                                unlocked: lvl.unlocked,
                            });
                        } else if (Array.isArray(lvl)) {
                            list.push(...lvl);
                        }
                    });
                }
                setCityItems(list);
            })
            .catch(() => {});
    }, [isGuest]);

    const handleSelectAvatar = (id: string) => {
        setSelectedAvatarId(id);
        localStorage.setItem('mc_avatar_id', id);
    };

    const resolveStatus = (key: string): string => {
        if (isGuest) return 'AVAILABLE';

        // Matching précis par location exacte (BIBLIOTHEQUE, LABORATOIRE, FORET, ARENE)
        // pour éviter les faux positifs de tokens flous.
        const locationByKey: Record<string, string> = {
            QUIZ: 'BIBLIOTHEQUE',
            MEMORY: 'FORET',
            LOGIC: 'LABORATOIRE',
            ARENA: 'ARENE',
            TRAITOR: 'TRAITOR',
            ESCAPE_ROOM: 'ESCAPE_ROOM',
        };

        const targetLocation = locationByKey[key];
        const match = cityItems.find((item) => {
            const loc = (item.location || '').toUpperCase();
            return loc === targetLocation;
        });

        if (match) {
            // Le status backend fait foi (il intègre déjà le blocage admin
            // et la règle « terminé ») : LOCKED > COMPLETED > AVAILABLE.
            // NB : une zone terminée a unlocked=false côté API — ne pas
            // utiliser unlocked seul, sinon les jeux finis restent LOCKED.
            if (match.status === 'LOCKED') return 'LOCKED';
            if (match.completed === true || match.status === 'COMPLETED') return 'COMPLETED';
            return 'AVAILABLE';
        }

        // Fallback : pas de match → LOCKED par défaut
        return 'LOCKED';
    };

    const handleBuildingClick = (zone: ZoneConfig, status: string) => {
        if (isGuest) {
            setGuestZone(zone);
            return;
        }
        if (status === 'LOCKED') {
            toast.warning("Terminez d'abord le lieu précédent pour débloquer celui-ci.");
            return;
        }
        if (show3D) {
            setPendingZone(zone);
            toast.info(`Déplacement vers ${zone.label}...`);
        } else {
            navigate(zone.route);
        }
    };

    const activeAvatar = AVATAR_OPTIONS.find((a) => a.id === selectedAvatarId) ?? AVATAR_OPTIONS[0];

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.86), rgba(6, 10, 24, 0.94)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 1240, margin: '0 auto' }}>
                {isGuest && (
                    <div
                        className="mc-card"
                        style={{
                            padding: '0.9rem 1.25rem',
                            marginBottom: '1.25rem',
                            borderColor: 'rgba(56, 189, 248, 0.5)',
                            background: 'rgba(12, 24, 48, 0.92)',
                            display: 'flex',
                            alignItems: 'center',
                            justifyContent: 'space-between',
                            gap: '1rem',
                            flexWrap: 'wrap',
                        }}
                    >
                        <div style={{ display: 'inline-flex', alignItems: 'center', gap: 8, color: '#e2e8f0', fontSize: '0.92rem' }}>
                            <Eye size={18} color="#38bdf8" />
                            <span><strong>Mode Visiteur :</strong> vous pouvez explorer la ville 3D et découvrir les lieux sans pouvoir jouer.</span>
                        </div>
                        <button type="button" className="mc-btn" onClick={() => navigate('/login')}>
                            Se connecter pour jouer
                        </button>
                    </div>
                )}

                <div
                    style={{
                        display: 'flex',
                        justifyContent: 'space-between',
                        alignItems: 'center',
                        flexWrap: 'wrap',
                        gap: '1rem',
                        marginBottom: '1.25rem',
                    }}
                >
                    <div>
                        <h1 style={{ margin: '0 0 0.25rem', fontSize: '2rem' }}>
                            Explorez <span style={{ color: '#f5c542' }}>Mystery City</span>
                        </h1>
                        <p style={{ margin: 0, color: '#cbd5e1' }}>
                            Choisissez votre héros, déplacez-le (ZQSD / flèches ou clic sur un lieu) et entrez dans chaque bâtiment.
                        </p>
                    </div>

                    <button
                        type="button"
                        onClick={() => setShow3D((prev) => !prev)}
                        className="mc-btn-secondary"
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                    >
                        <Box size={16} /> {show3D ? 'Masquer la 3D' : 'Activer la vue 3D'}
                    </button>
                </div>

                <div
                    className="mc-card"
                    style={{
                        padding: '0.9rem 1rem',
                        marginBottom: '1.25rem',
                        display: 'flex',
                        alignItems: 'center',
                        gap: '0.75rem',
                        overflowX: 'auto',
                    }}
                >
                    <span style={{ fontSize: '0.85rem', color: '#f5c542', fontWeight: 700, whiteSpace: 'nowrap' }}>
                        Choisir mon avatar :
                    </span>
                    {AVATAR_OPTIONS.map((av) => {
                        const selected = av.id === activeAvatar.id;
                        return (
                            <button
                                key={av.id}
                                type="button"
                                onClick={() => handleSelectAvatar(av.id)}
                                style={{
                                    display: 'inline-flex',
                                    alignItems: 'center',
                                    gap: 8,
                                    padding: '0.35rem 0.7rem 0.35rem 0.35rem',
                                    borderRadius: 999,
                                    border: selected ? `2px solid ${av.color}` : '1px solid rgba(148,163,184,0.28)',
                                    background: selected ? 'rgba(245,197,66,0.16)' : 'rgba(15,23,42,0.75)',
                                    color: '#f8fafc',
                                    cursor: 'pointer',
                                    whiteSpace: 'nowrap',
                                }}
                            >
                                <img
                                    src={av.src}
                                    alt={av.label}
                                    style={{ width: 32, height: 32, borderRadius: '50%', objectFit: 'cover' }}
                                />
                                <span style={{ fontSize: '0.85rem', fontWeight: selected ? 700 : 500 }}>{av.label}</span>
                            </button>
                        );
                    })}
                </div>

                {show3D && (
                    <div
                        className="mc-card"
                        style={{ height: 480, marginBottom: '1.75rem', overflow: 'hidden', position: 'relative' }}
                    >
                        <div
                            ref={labelLayerRef}
                            style={{ position: 'absolute', inset: 0, pointerEvents: 'none', zIndex: 20, overflow: 'hidden' }}
                        />
                        <Suspense
                            fallback={
                                <div
                                    style={{
                                        height: '100%',
                                        display: 'flex',
                                        alignItems: 'center',
                                        justifyContent: 'center',
                                        color: '#94a3b8',
                                    }}
                                >
                                    Chargement de la scène 3D...
                                </div>
                            }
                        >
                            <SceneErrorBoundary>
                                <City3DScene
                                    zones={DEFAULT_ZONES}
                                    resolveStatus={resolveStatus}
                                    avatarSrc={activeAvatar.src}
                                    avatarColor={activeAvatar.color}
                                    targetPos={pendingZone ? pendingZone.pos : null}
                                    onBuildingClick={handleBuildingClick}
                                    onArriveTarget={() => {
                                        if (pendingZone && !isGuest) {
                                            const route = pendingZone.route;
                                            setPendingZone(null);
                                            navigate(route);
                                        }
                                    }}
                                    labelPortalRef={labelLayerRef}
                                />
                            </SceneErrorBoundary>
                        </Suspense>
                    </div>
                )}

                <div
                    style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(290px, 1fr))',
                        gap: '1.35rem',
                    }}
                >
                    {DEFAULT_ZONES.map((zone) => {
                        const status = resolveStatus(zone.key);
                        const isLocked = !isGuest && status === 'LOCKED';
                        const isCompleted = !isGuest && status === 'COMPLETED';

                        return (
                            <div
                                key={zone.key}
                                onClick={() => handleBuildingClick(zone, status)}
                                className="mc-card"
                                style={{
                                    overflow: 'hidden',
                                    cursor: isLocked ? 'not-allowed' : 'pointer',
                                    opacity: isLocked ? 0.68 : 1,
                                    borderColor: isCompleted
                                        ? 'rgba(34, 197, 94, 0.5)'
                                        : isLocked
                                            ? 'rgba(148, 163, 184, 0.2)'
                                            : 'rgba(245, 197, 66, 0.4)',
                                }}
                            >
                                <div style={{ height: 170, position: 'relative' }}>
                                    <img
                                        src={zone.image}
                                        alt={zone.label}
                                        style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                                    />
                                    <span
                                        style={{
                                            position: 'absolute',
                                            top: 10,
                                            left: 10,
                                            padding: '0.3rem 0.75rem',
                                            borderRadius: 10,
                                            fontSize: '0.95rem',
                                            fontWeight: 800,
                                            letterSpacing: '0.02em',
                                            background: 'rgba(7, 11, 25, 0.82)',
                                            color: '#f8fafc',
                                            textShadow: '0 1px 3px rgba(0,0,0,0.8)',
                                        }}
                                    >
                                        {zone.label}
                                    </span>
                                    <img
                                        src={zone.buildingImage}
                                        alt=""
                                        style={{
                                            position: 'absolute',
                                            bottom: 8,
                                            left: 10,
                                            width: 62,
                                            height: 62,
                                            objectFit: 'contain',
                                            filter: 'drop-shadow(0 6px 10px rgba(0,0,0,0.65))',
                                        }}
                                    />
                                    <span
                                        style={{
                                            position: 'absolute',
                                            top: 10,
                                            right: 10,
                                            padding: '0.28rem 0.65rem',
                                            borderRadius: 999,
                                            fontSize: '0.75rem',
                                            fontWeight: 700,
                                            background: 'rgba(7, 11, 25, 0.88)',
                                            color: isGuest ? '#38bdf8' : isCompleted ? '#4ade80' : isLocked ? '#94a3b8' : '#f5c542',
                                            display: 'inline-flex',
                                            alignItems: 'center',
                                            gap: 4,
                                        }}
                                    >
                                        {isGuest && <Eye size={12} />}
                                        {!isGuest && isLocked && <Lock size={12} />}
                                        {!isGuest && isCompleted && <CheckCircle2 size={12} />}
                                        {!isGuest && !isLocked && !isCompleted && <Sparkles size={12} />}
                                        {isGuest ? 'Aperçu' : isCompleted ? 'Terminé' : isLocked ? 'Verrouillé' : 'Disponible'}
                                    </span>
                                </div>

                                <div style={{ padding: '1.15rem' }}>
                                    <div style={{ fontSize: '0.78rem', color: '#94a3b8', marginBottom: 4 }}>
                                        Niveau {zone.level} · {zone.label}
                                    </div>
                                    <h3 style={{ margin: '0 0 0.85rem', fontSize: '1.15rem' }}>{zone.gameLabel}</h3>

                                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: isLocked ? '#94a3b8' : isGuest ? '#38bdf8' : '#f5c542', fontWeight: 600, fontSize: '0.9rem' }}>
                                        {isGuest ? (
                                            <>
                                                <Eye size={15} /> Voir la description (connexion requise)
                                            </>
                                        ) : isLocked ? (
                                            <>
                                                <Lock size={15} /> Terminez d&apos;abord le jeu précédent
                                            </>
                                        ) : (
                                            <>
                                                <Play size={15} /> {isCompleted ? 'Rejouer' : 'Entrer et jouer'}
                                            </>
                                        )}
                                    </div>
                                </div>
                            </div>
                        );
                    })}
                </div>
            </div>

            {guestZone && (
                <div
                    onClick={() => setGuestZone(null)}
                    style={{
                        position: 'fixed',
                        inset: 0,
                        background: 'rgba(4, 8, 20, 0.78)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        zIndex: 1000,
                        padding: '1rem',
                    }}
                >
                    <div
                        className="mc-card"
                        onClick={(e) => e.stopPropagation()}
                        style={{
                            maxWidth: 520,
                            width: '100%',
                            overflow: 'hidden',
                            background: 'rgba(10, 15, 32, 0.97)',
                            border: `1px solid ${guestZone.color}55`,
                        }}
                    >
                        <div style={{ position: 'relative', height: 180 }}>
                            <img
                                src={guestZone.image}
                                alt={guestZone.label}
                                style={{ width: '100%', height: '100%', objectFit: 'cover' }}
                            />
                            <button
                                type="button"
                                onClick={() => setGuestZone(null)}
                                aria-label="Fermer"
                                style={{
                                    position: 'absolute',
                                    top: 10,
                                    right: 10,
                                    width: 34,
                                    height: 34,
                                    borderRadius: '50%',
                                    border: 'none',
                                    background: 'rgba(7,11,25,0.85)',
                                    color: '#e2e8f0',
                                    cursor: 'pointer',
                                    display: 'flex',
                                    alignItems: 'center',
                                    justifyContent: 'center',
                                }}
                            >
                                <X size={18} />
                            </button>
                            <div
                                style={{
                                    position: 'absolute',
                                    bottom: 10,
                                    left: 14,
                                    color: guestZone.color,
                                    fontWeight: 800,
                                    fontSize: '0.8rem',
                                    letterSpacing: '0.06em',
                                    textTransform: 'uppercase',
                                    textShadow: '0 2px 6px rgba(0,0,0,0.8)',
                                }}
                            >
                                Niveau {guestZone.level} · {guestZone.gameLabel}
                            </div>
                        </div>
                        <div style={{ padding: '1.35rem 1.5rem 1.6rem' }}>
                            <h2 style={{ margin: '0 0 0.6rem', fontSize: '1.4rem' }}>{guestZone.label}</h2>
                            <p style={{ margin: '0 0 1.3rem', color: '#cbd5e1', lineHeight: 1.6, fontSize: '0.95rem' }}>
                                {guestZone.description}
                            </p>
                            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
                                <button
                                    type="button"
                                    className="mc-btn"
                                    onClick={() => navigate('/login')}
                                    style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
                                >
                                    <Lock size={15} /> Se connecter pour jouer
                                </button>
                                <button
                                    type="button"
                                    className="mc-btn-secondary"
                                    onClick={() => setGuestZone(null)}
                                >
                                    Fermer
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
}