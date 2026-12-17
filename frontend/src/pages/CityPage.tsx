import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { toast } from 'sonner';
import { Lock, CheckCircle2, Play, Sparkles, Box } from 'lucide-react';
import { Canvas } from '@react-three/fiber';
import { OrbitControls } from '@react-three/drei';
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

const DEFAULT_ZONES: {
    key: string;
    label: string;
    gameLabel: string;
    level: number;
    image: string;
    route: string;
}[] = [
    {
        key: 'QUIZ',
        label: 'Bibliothèque',
        gameLabel: 'Quiz (4 catégories)',
        level: 1,
        image: '/images/04_fond_room_bibliotheque_globe.png',
        route: '/solo/quiz',
    },
    {
        key: 'MEMORY',
        label: 'Forêt',
        gameLabel: 'Memory',
        level: 1,
        image: '/images/06_fond_foret.png',
        route: '/solo/memory',
    },
    {
        key: 'LOGIC',
        label: 'Laboratoire',
        gameLabel: 'Énigmes logiques',
        level: 1,
        image: '/images/05_fond_laboratoire.png',
        route: '/solo/enigmes',
    },
    {
        key: 'ARENA',
        label: 'Arène',
        gameLabel: 'Quiz chronométré',
        level: 1,
        image: '/images/07_fond_arene.png',
        route: '/solo/arena',
    },
    {
        key: 'TRAITOR',
        label: 'Place du Traître',
        gameLabel: 'Le Traître (6–10 joueurs)',
        level: 2,
        image: '/images/03_carte_ville_sans_etiquettes.png',
        route: '/multi/TRAITOR',
    },
    {
        key: 'ESCAPE_ROOM',
        label: 'Escape Room',
        gameLabel: 'Coopération (3–5 joueurs)',
        level: 3,
        image: '/images/08_fond_escape_room.png',
        route: '/multi/ESCAPE_ROOM',
    },
];

function CityMiniScene({ show3D }: { show3D: boolean }) {
    if (!show3D) return null;
    return (
        <div
            className="mc-card"
            style={{ height: 220, marginBottom: '1.5rem', overflow: 'hidden', position: 'relative' }}
        >
            <div
                style={{
                    position: 'absolute',
                    top: 10,
                    left: 12,
                    zIndex: 2,
                    fontSize: '0.8rem',
                    color: '#f5c542',
                    background: 'rgba(7,11,25,0.75)',
                    padding: '4px 10px',
                    borderRadius: 999,
                }}
            >
                Vue 3D interactive (glisser pour tourner)
            </div>
            <Canvas camera={{ position: [0, 5, 7], fov: 45 }}>
                <ambientLight intensity={0.7} />
                <directionalLight position={[5, 8, 5]} intensity={1.2} color="#fde68a" />
                {[-3, 0, 3].map((x, idx) => (
                    <mesh key={idx} position={[x, 0.75, idx === 1 ? -1 : 1]}>
                        <boxGeometry args={[1.3, 1.5, 1.3]} />
                        <meshStandardMaterial color={idx === 0 ? '#38bdf8' : idx === 1 ? '#f5c542' : '#8b5cf6'} />
                    </mesh>
                ))}
                <mesh rotation={[-Math.PI / 2, 0, 0]} position={[0, 0, 0]}>
                    <planeGeometry args={[14, 10]} />
                    <meshStandardMaterial color="#111827" />
                </mesh>
                <OrbitControls enablePan={false} maxPolarAngle={Math.PI / 2.2} minDistance={4} maxDistance={12} />
            </Canvas>
        </div>
    );
}

export function CityPage() {
    const { user } = useAuth();
    const navigate = useNavigate();
    const [cityItems, setCityItems] = useState<CityLocationItem[]>([]);
    const [show3D, setShow3D] = useState<boolean>(!(user?.lightMode ?? false));

    useEffect(() => {
        setShow3D(!(user?.lightMode ?? false));
    }, [user?.lightMode]);

    useEffect(() => {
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
            .catch(() => {
                // Repli si /api/city renvoie un format différent ou est en cours d'ajustement
            });
    }, []);

    const resolveStatus = (key: string, defaultUnlocked: boolean) => {
        const match = cityItems.find((item) => {
            const hay = `${item.gameType || ''} ${item.location || ''} ${item.name || ''} ${item.title || ''}`.toUpperCase();
            return hay.includes(key.replace('_', ' ')) || hay.includes(key);
        });

        if (match) {
            if (match.status === 'COMPLETED' || match.completed) return 'COMPLETED';
            if (match.status === 'AVAILABLE' || match.unlocked) return 'AVAILABLE';
            if (match.status === 'LOCKED' || match.unlocked === false) return 'LOCKED';
        }
        return defaultUnlocked ? 'AVAILABLE' : 'LOCKED';
    };

    const handleZoneClick = (
        zone: (typeof DEFAULT_ZONES)[number],
        status: string
    ) => {
        if (status === 'LOCKED') {
            toast.warning("Terminez d'abord le jeu précédent");
            return;
        }
        navigate(zone.route);
    };

    return (
        <div style={{ maxWidth: 1200, margin: '0 auto', padding: '2rem 1.25rem' }}>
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
                    <h1 style={{ margin: '0 0 0.25rem', fontSize: '1.9rem' }}>
                        Carte de <span style={{ color: '#f5c542' }}>Mystery City</span>
                    </h1>
                    <p style={{ margin: 0, color: '#94a3b8' }}>
                        Sélectionnez un lieu pour lancer votre défi et débloquer la suite de la ville.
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

            <CityMiniScene show3D={show3D} />

            <div className="mc-card" style={{ padding: '1rem', marginBottom: '1.75rem' }}>
                <img
                    src="/images/03_carte_ville_sans_etiquettes.png"
                    alt="Carte Mystery City"
                    style={{
                        width: '100%',
                        maxHeight: 300,
                        objectFit: 'cover',
                        borderRadius: 12,
                        display: 'block',
                    }}
                />
            </div>

            <div
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(290px, 1fr))',
                    gap: '1.35rem',
                }}
            >
                {DEFAULT_ZONES.map((zone, index) => {
                    const defaultUnlocked = index === 0 || cityItems.length === 0;
                    const status = resolveStatus(zone.key, defaultUnlocked);
                    const isLocked = status === 'LOCKED';
                    const isCompleted = status === 'COMPLETED';

                    return (
                        <div
                            key={zone.key}
                            onClick={() => handleZoneClick(zone, status)}
                            className="mc-card"
                            style={{
                                overflow: 'hidden',
                                cursor: isLocked ? 'not-allowed' : 'pointer',
                                opacity: isLocked ? 0.68 : 1,
                                borderColor: isCompleted
                                    ? 'rgba(34, 197, 94, 0.45)'
                                    : isLocked
                                        ? 'rgba(148, 163, 184, 0.2)'
                                        : 'rgba(245, 197, 66, 0.4)',
                            }}
                        >
                            <div style={{ height: 150, position: 'relative' }}>
                                <img
                                    src={zone.image}
                                    alt={zone.label}
                                    style={{ width: '100%', height: '100%', objectFit: 'cover' }}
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
                                        background: 'rgba(7, 11, 25, 0.85)',
                                        color: isCompleted ? '#22c55e' : isLocked ? '#94a3b8' : '#f5c542',
                                        display: 'inline-flex',
                                        alignItems: 'center',
                                        gap: 4,
                                    }}
                                >
                  {isLocked && <Lock size={12} />}
                                    {isCompleted && <CheckCircle2 size={12} />}
                                    {!isLocked && !isCompleted && <Sparkles size={12} />}
                                    {isCompleted ? 'Terminé' : isLocked ? 'Verrouillé' : 'Disponible'}
                </span>
                            </div>

                            <div style={{ padding: '1.15rem' }}>
                                <div style={{ fontSize: '0.78rem', color: '#94a3b8', marginBottom: 4 }}>
                                    Niveau {zone.level} · {zone.label}
                                </div>
                                <h3 style={{ margin: '0 0 0.85rem', fontSize: '1.15rem' }}>{zone.gameLabel}</h3>

                                <div style={{ display: 'flex', alignItems: 'center', gap: 6, color: isLocked ? '#94a3b8' : '#f5c542', fontWeight: 600, fontSize: '0.9rem' }}>
                                    {isLocked ? (
                                        <>
                                            <Lock size={15} /> Terminez d&apos;abord le jeu précédent
                                        </>
                                    ) : (
                                        <>
                                            <Play size={15} /> {isCompleted ? 'Rejouer' : 'Jouer'}
                                        </>
                                    )}
                                </div>
                            </div>
                        </div>
                    );
                })}
            </div>
        </div>
    );
}