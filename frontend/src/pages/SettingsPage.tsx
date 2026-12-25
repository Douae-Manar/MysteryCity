import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { toast } from 'sonner';
import { ArrowLeft, Bell, BookOpen, Save, User } from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

const AVATAR_OPTIONS = [
    { id: 'avatar_01', label: 'Aventurier', src: '/avatar_01.png', color: '#38bdf8' },
    { id: 'avatar_02', label: 'Explorateur', src: '/avatar_02.png', color: '#f5c542' },
    { id: 'avatar_03', label: 'Érudite', src: '/avatar_03.png', color: '#a78bfa' },
    { id: 'avatar_04', label: 'Détective', src: '/avatar_04.png', color: '#22c55e' },
    { id: 'avatar_05', label: 'Scientifique', src: '/avatar_05.png', color: '#f97316' },
    { id: 'avatar_06', label: 'Stratège', src: '/avatar_06.png', color: '#ef4444' },
];

function Section({ icon, title, children }: { icon: React.ReactNode; title: string; children: React.ReactNode }) {
    return (
        <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9,14,30,0.92)', display: 'flex', flexDirection: 'column', gap: '0.9rem' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: '#f5c542', fontWeight: 700, fontSize: '1.05rem' }}>
                {icon} {title}
            </div>
            {children}
        </div>
    );
}

/** Règlement complet : règles de chaque jeu, notations et déblocage des niveaux. */
function ReglesBloc() {
    const bloc: React.CSSProperties = {
        padding: '0.7rem 0.9rem',
        borderRadius: 10,
        background: 'rgba(15,23,42,0.6)',
        border: '1px solid rgba(148,163,184,0.15)',
    };
    const titre: React.CSSProperties = { color: '#f5c542', fontWeight: 700, fontSize: '0.92rem', marginBottom: 6 };
    const liste: React.CSSProperties = { margin: 0, paddingLeft: '1.1rem', color: '#cbd5e1', fontSize: '0.85rem', lineHeight: 1.55 };

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
            {/* ===== Niveaux & XP ===== */}
            <div style={bloc}>
                <div style={titre}>🏆 Niveaux & XP</div>
                <ul style={liste}>
                    <li><strong>Niveau</strong> = √(XP total ÷ 100) + 1 — chaque palier demande de plus en plus d'XP.</li>
                    <li>Gagne de l'XP à chaque partie : victoire ou participation.</li>
                    <li>Maximum <strong>5 parties avec XP par jour</strong>.</li>
                </ul>
            </div>

            {/* ===== Place du Traître ===== */}
            <div style={bloc}>
                <div style={titre}>🗡️ Place du Traître (multijoueur)</div>
                <ul style={liste}>
                    <li><strong>Rôles</strong> : 1 traître (2 si 8+ joueurs), 1-2 détectives, le reste sont innocents. Chaque innocent reçoit une <strong>carte secrète</strong> (objet de la mission) — le traître n'en a pas.</li>
                    <li><strong>Traître</strong> : connaît l'identité de ses alliés (message privé). Sa mission : se fondre dans la masse et survivre. Il peut voter pour n'importe qui, même un allié (dangereux !).</li>
                    <li><strong>Détective</strong> : <strong>2 enquêtes max par partie</strong> (1 par round) — réponse privée : « traître » ou « innocent ».</li>
                    <li><strong>Déroulement d'un round</strong> : Discussion & Enquêtes (2 min, chat ouvert) → Vote (2 min) → Résultats (10 s). La carte de chaque exclu est <strong>révélée à tous</strong>.</li>
                    <li><strong>Vote</strong> : 1 vote par joueur, pas contre soi-même. <strong>Égalité</strong> → le vote est refait une fois ; encore égalité → personne n'est exclu.</li>
                    <li><strong>Victoire innocents</strong> : exclure tous les traîtres. <strong>Victoire traîtres</strong> : il reste au moins autant de traîtres vivants que d'innocents.</li>
                    <li><strong>XP</strong> : victoire 120 (1re) puis 30 — défaite 10.</li>
                </ul>
            </div>

            {/* ===== Escape Room ===== */}
            <div style={bloc}>
                <div style={titre}>🔐 Escape Room Coopératif</div>
                <ul style={liste}>
                    <li>Toute l'équipe coopère : <strong>7 énigmes</strong> tirées au sort, indices répartis entre les joueurs.</li>
                    <li>Il faut résoudre <strong>4 énigmes minimum</strong> en <strong>10 minutes</strong>.</li>
                    <li><strong>3 essais d'équipe</strong> par énigme — après 3 fautes, l'énigme est abandonnée.</li>
                    <li><strong>XP</strong> : victoire 150 (1re) puis 50 — échec : pas d'XP.</li>
                </ul>
            </div>

            {/* ===== Jeux solo & déblocage ===== */}
            <div style={bloc}>
                <div style={titre}>🏘️ Jeux solo & déblocage des lieux</div>
                <ul style={liste}>
                    <li><strong>Bibliothèque</strong> : Quiz du Savoir · <strong>Forêt</strong> : Memory des Runes · <strong>Laboratoire</strong> : Objets Cachés & Puzzle (logique) · <strong>Arène</strong> : défis avancés.</li>
                    <li>Termine <strong>tous les défis</strong> d'un lieu pour débloquer le <strong>suivant</strong> (Bibliothèque → Forêt → Laboratoire → Arène).</li>
                    <li>Chaque défi réussi rapporte son <strong>XP de récompense</strong> (50 XP par défaut).</li>
                    <li>La multijoueur (Traître / Escape Room) se débloque après la progression solo.</li>
                </ul>
            </div>

            {/* ===== Bon à savoir ===== */}
            <div style={{ ...bloc, borderColor: 'rgba(245,197,66,0.3)' }}>
                <div style={titre}>💡 Bon à savoir</div>
                <ul style={liste}>
                    <li>Les IA complètent les salons si besoin — tu peux jouer même seul.</li>
                    <li>Le chat reste ouvert pendant toute la partie ; il est effacé à la fin.</li>
                    <li>Tu peux <strong>noter chaque partie</strong> à la fin (étoiles + commentaire, facultatif).</li>
                </ul>
            </div>
        </div>
    );
}

export function SettingsPage() {
    const { user, refreshUser } = useAuth();
    const [username, setUsername] = useState(user?.username || '');
    const [email, setEmail] = useState(user?.email || '');
    const [lightMode, setLightMode] = useState(Boolean(user?.lightMode));
    const [saving, setSaving] = useState(false);
    const [avatarId, setAvatarId] = useState(() => localStorage.getItem('mc_avatar_id') || AVATAR_OPTIONS[0].id);

    useEffect(() => {
        if (user) {
            setUsername(user.username || '');
            setEmail(user.email || '');
            setLightMode(Boolean(user.lightMode));
        }
        if (!user || user.guest) return;
        let cancelled = false;
        apiFetch<{ lightMode?: boolean }>('/settings')
            .then((res) => {
                if (!cancelled && typeof res?.lightMode === 'boolean') {
                    setLightMode(res.lightMode);
                }
            })
            .catch(() => {});
        return () => {
            cancelled = true;
        };
    }, [user]);

    const handleSave = async (e: FormEvent) => {
        e.preventDefault();
        setSaving(true);
        try {
            // PUT /api/me accepte username, email et lightMode
            await apiFetch('/me', {
                method: 'PUT',
                body: JSON.stringify({
                    username: username.trim(),
                    email: email.trim(),
                    lightMode,
                }),
            });
            localStorage.setItem('mc_avatar_id', avatarId);
            await refreshUser();
            toast.success('Profil enregistré');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Sauvegarde impossible');
        } finally {
            setSaving(false);
        }
    };

    const avatarActuel = AVATAR_OPTIONS.find((a) => a.id === avatarId) ?? AVATAR_OPTIONS[0];

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.84), rgba(6, 10, 24, 0.94)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 640, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: '1.15rem' }}>
                <div>
                    <Link to="/city" style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontWeight: 600 }}>
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                </div>

                <form onSubmit={handleSave} style={{ display: 'flex', flexDirection: 'column', gap: '1.15rem' }}>
                    {/* ===== Mon profil : avatar + pseudo + email ===== */}
                    <Section icon={<User size={18} />} title="Mon profil">
                        {/* Aperçu : image d'avatar + pseudo + email */}
                        <div style={{ display: 'flex', alignItems: 'center', gap: 14, padding: '0.75rem', borderRadius: 12, background: 'rgba(15,23,42,0.65)', border: '1px solid rgba(148,163,184,0.2)' }}>
                            <img
                                src={avatarActuel.src}
                                alt={avatarActuel.label}
                                style={{ width: 64, height: 64, borderRadius: '50%', objectFit: 'cover', border: `2px solid ${avatarActuel.color}` }}
                            />
                            <div style={{ minWidth: 0 }}>
                                <div style={{ color: '#f8fafc', fontWeight: 700, fontSize: '1.05rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                                    {username || 'Joueur'}
                                </div>
                                <div style={{ color: '#94a3b8', fontSize: '0.85rem', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                                    {email || 'aucun email'}
                                </div>
                                <div style={{ color: '#f5c542', fontSize: '0.78rem', marginTop: 2 }}>{avatarActuel.label}</div>
                            </div>
                        </div>

                        <label style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                            <span style={{ color: '#cbd5e1', fontSize: '0.9rem' }}>Pseudo</span>
                            <input
                                className="mc-input"
                                value={username}
                                onChange={(e) => setUsername(e.target.value)}
                                required
                                minLength={3}
                                maxLength={50}
                            />
                        </label>
                        <label style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                            <span style={{ color: '#cbd5e1', fontSize: '0.9rem' }}>Email</span>
                            <input
                                className="mc-input"
                                type="email"
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                placeholder="ton@email.com"
                            />
                        </label>

                        {/* Choix de l'image d'avatar */}
                        <div>
                            <div style={{ color: '#cbd5e1', fontSize: '0.9rem', marginBottom: 8 }}>Image d'avatar</div>
                            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
                                {AVATAR_OPTIONS.map((av) => (
                                    <button
                                        key={av.id}
                                        type="button"
                                        onClick={() => { setAvatarId(av.id); localStorage.setItem('mc_avatar_id', av.id); }}
                                        style={{
                                            display: 'flex',
                                            flexDirection: 'column',
                                            alignItems: 'center',
                                            gap: 6,
                                            padding: '0.6rem 0.4rem',
                                            borderRadius: 12,
                                            border: avatarId === av.id ? `2px solid ${av.color}` : '2px solid rgba(148,163,184,0.2)',
                                            background: avatarId === av.id ? 'rgba(245,197,66,0.08)' : 'rgba(15,23,42,0.6)',
                                            cursor: 'pointer',
                                            color: '#e2e8f0',
                                            fontSize: '0.78rem',
                                        }}
                                    >
                                        <img src={av.src} alt={av.label} style={{ width: 52, height: 52, borderRadius: '50%', objectFit: 'cover' }} />
                                        {av.label}
                                    </button>
                                ))}
                            </div>
                        </div>

                        <label style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer', color: '#e2e8f0', fontSize: '0.9rem' }}>
                            <input
                                type="checkbox"
                                checked={lightMode}
                                onChange={(e) => setLightMode(e.target.checked)}
                            />
                            <span>Mode léger (désactiver la 3D par défaut sur la ville)</span>
                        </label>
                    </Section>

                    {/* ===== Règlement & niveaux ===== */}
                    <Section icon={<BookOpen size={18} />} title="Règlement & Niveaux">
                        <ReglesBloc />
                    </Section>

                    {/* ===== Notifications ===== */}
                    <Section icon={<Bell size={18} />} title="Notifications">
                        <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.85rem' }}>
                            Retrouve tes avis et messages importants dans le centre de notifications.
                        </p>
                        <Link to="/notifications" className="mc-btn-secondary" style={{ alignSelf: 'flex-start', textDecoration: 'none' }}>
                            Ouvrir les notifications
                        </Link>
                    </Section>

                    <button type="submit" className="mc-btn" disabled={saving} style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}>
                        <Save size={16} /> {saving ? 'Enregistrement...' : 'Enregistrer le profil'}
                    </button>
                </form>

            </div>
        </div>
    );
}
