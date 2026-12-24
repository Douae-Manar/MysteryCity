import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Lock, CheckCircle2, Play, Sparkles, Box, Eye } from 'lucide-react';
import { Canvas, useFrame, useLoader } from '@react-three/fiber';
import { OrbitControls, Text, Billboard } from '@react-three/drei';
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
        gameLabel: 'Énigmes logiques',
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
                        }: {
    zone: ZoneConfig;
    status: string;
    onSelect: (zone: ZoneConfig, status: string) => void;
}) {
    const texture = useLoader(THREE.TextureLoader, zone.buildingImage);
    const isLocked = status === 'LOCKED';
    const isCompleted = status === 'COMPLETED';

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
            <Billboard position={[0, 4.05, 0]}>
                <Text
                    fontSize={0.44}
                    color={isCompleted ? '#4ade80' : isLocked ? '#94a3b8' : '#f5c542'}
                    outlineWidth={0.04}
                    outlineColor="#050916"
                    anchorX="center"
                    anchorY="middle"
                >
                    {`${isLocked ? '🔒 ' : isCompleted ? '✔ ' : ''}${zone.label}`}
                </Text>
            </Billboard>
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

function City3DScene({
                         zones,
                         resolveStatus,
                         avatarSrc,
                         avatarColor,
                         targetPos,
                         onBuildingClick,
                         onArriveTarget,
                     }: {
    zones: ZoneConfig[];
    resolveStatus: (key: string, idx: number) => string;
    avatarSrc: string;
    avatarColor: string;
    targetPos: [number, number, number] | null;
    onBuildingClick: (zone: ZoneConfig, status: string) => void;
    onArriveTarget: () => void;
}) {
    return (
        <Canvas camera={{ position: [0, 11.5, 15.5], fov: 44 }}>
            <color attach="background" args={['#091024']} />
            <fog attach="fog" args={['#091024', 20, 44]} />
            <ambientLight intensity={1.05} />
            <directionalLight position={[10, 18, 12]} intensity={1.15} color="#fff7d6" />

            <GroundPlane />

            {zones.map((zone, idx) => (
                <BuildingSprite
                    key={zone.key}
                    zone={zone}
                    status={resolveStatus(zone.key, idx)}
                    onSelect={onBuildingClick}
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

    const resolveStatus = (key: string, index: number): string => {
        if (isGuest) return 'AVAILABLE';

        const aliases: Record<string, string[]> = {
            QUIZ: ['QUIZ', 'BIBLIOTHEQUE', 'LIBRARY'],
            MEMORY: ['MEMORY', 'FORET', 'FOREST'],
            LOGIC: ['LOGIC', 'ENIGME', 'LABORATOIRE', 'LAB'],
            ARENA: ['ARENA', 'ARENE'],
            TRAITOR: ['TRAITOR', 'TRAITRE'],
            ESCAPE_ROOM: ['ESCAPE_ROOM', 'ESCAPE'],
        };

        const tokens = aliases[key] ?? [key];
        const match = cityItems.find((item) => {
            const hay = `${item.gameType || ''} ${item.location || ''} ${item.name || ''} ${item.title || ''}`
                .toUpperCase()
                .normalize('NFD')
                .replace(/[\u0300-\u036f]/g, '');
            return tokens.some((t) => hay.includes(t));
        });

        if (match) {
            if (match.status === 'COMPLETED' || match.completed) return 'COMPLETED';
            if (match.status === 'AVAILABLE' || match.unlocked) return 'AVAILABLE';
            if (match.status === 'LOCKED' || match.unlocked === false) return 'LOCKED';
        }

        if (cityItems.length === 0) {
            return index === 0 ? 'AVAILABLE' : 'LOCKED';
        }

        const prevKey = DEFAULT_ZONES[index - 1]?.key;
        if (prevKey) {
            const prevStatus = resolveStatus(prevKey, index - 1);
            if (prevStatus !== 'COMPLETED') return 'LOCKED';
        }
        return index === 0 ? 'AVAILABLE' : 'LOCKED';
    };

    const handleBuildingClick = (zone: ZoneConfig, status: string) => {
        if (isGuest) {
            toast.info(`Aperçu visiteur : ${zone.label} — ${zone.gameLabel}. Connectez-vous pour jouer.`);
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
                        />
                    </div>
                )}

                <div
                    style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(290px, 1fr))',
                        gap: '1.35rem',
                    }}
                >
                    {DEFAULT_ZONES.map((zone, index) => {
                        const status = resolveStatus(zone.key, index);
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
                                            color: isGuest ? '#38bdf8' : isCompleted ? '#22c55e' : isLocked ? '#94a3b8' : '#f5c542',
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
        </div>
    );
}