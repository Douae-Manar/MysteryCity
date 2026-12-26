import { useCallback, useEffect, useState } from 'react';
import type { CSSProperties, ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { toast } from 'sonner';
import {
    Shield, RefreshCw, Users, Layers, Sparkles, MessageSquare,
    Settings2, Megaphone, Trash2, Check, X, Bot, UserCog, Unlock, Lock, Bell,
    BarChart3, Trophy,
} from 'lucide-react';
import { apiFetch, ApiError } from '../api/client';
import { useAuth } from '../context/AuthContext';

// ---------------------------------------------------------------------------
// Types alignés sur les entités/DTO du backend (AdminResource)
// ---------------------------------------------------------------------------

interface AdminStats {
    totalUsers?: number;
    totalQuestions?: number;
    questionsActives?: number;
    questionsInactives?: number;
    questionsGenereesIA?: number;
    totalObjetsCache?: number;
    totalEnigmes?: number;
    totalSessions?: number;
    totalAttempts?: number;
    totalFeedbacks?: number;
    averageRating?: number;
    averageRatingSolo?: number;
    averageRatingCollective?: number;
    partiesAujourdhui?: number;
    tentativesAujourdhui?: number;
    tentativesReussiesAujourdhui?: number;
    tauxReussiteSolo?: number;
    tauxReussiteEscape?: number;
    iaDisponible?: boolean;
}

interface AdminUser {
    id: number;
    username?: string;
    email?: string;
    role?: string;
    totalXp?: number;
    level?: number;
    active?: boolean;
    provider?: string;
    createdAt?: string;
}

interface AdminQuestion {
    id: number;
    questionText?: string;
    category?: string;
    difficulty?: string;
    points?: number;
    active?: boolean;
    origine?: string;
    challenge?: { id?: number; title?: string; type?: string };
}

interface AdminEnigme {
    id: number;
    title?: string;
    description?: string;
    solution?: string;
    clueText?: string;
    active?: boolean;
}

interface AdminFeedback {
    id: number;
    rating?: number;
    comment?: string;
    gameMode?: string;
    feedbackType?: string;
    sessionId?: number;
    createdAt?: string;
    user?: { id?: number; username?: string };
}

interface AdminNotification {
    id: number;
    title?: string;
    message?: string;
    actionUrl?: string;
    isRead?: boolean;
    createdAt?: string;
    type?: string;
    user?: { id?: number; username?: string };
}

interface ChallengeOption {
    id: number;
    title?: string;
    type?: string;
    location?: string;
}

const CATEGORIES = ['CULTURE', 'SCIENCES', 'PROGRAMMATION', 'PAYS_DRAPEAUX'];
// Cible de réserve de secours par catégorie : la génération ne produit
// que le manque vers ce seuil (top-up), jamais de doublon.
const CIBLE_RESERVE = 10;
const LOCATIONS = ['BIBLIOTHEQUE', 'FORET', 'LABORATOIRE', 'ARENE'];
// Seul le Quiz (Bibliothèque) consomme la table questions en jeu.
const TYPES_QUIZ = ['QUIZ'];

/** Zones de jeu débloquables manuellement par l'admin (clés backend). */
const ZONES_DEBLOCAGE: { key: string; label: string }[] = [
    { key: 'BIBLIOTHEQUE', label: '📚 Bibliothèque — Quiz' },
    { key: 'FORET', label: '🌲 Forêt — Memory' },
    { key: 'LABORATOIRE', label: '🧪 Laboratoire — Objets Cachés & Puzzle' },
    { key: 'ARENE', label: '⚔️ Arène — Arena' },
    { key: 'TRAITOR', label: '🗡️ Place du Traître' },
    { key: 'ESCAPE_ROOM', label: '🗝️ Escape Room' },
];

const REGLES_PAR_JEU: Record<string, { label: string; keys: string[] }> = {
    quiz: {
        label: '📚 Bibliothèque — Quiz',
        keys: ['xp_par_niveau'], // Les autres règles sont dans les challenges
    },
    memory: {
        label: '🌲 Forêt — Memory',
        keys: [], // Pas de règles spécifiques pour Memory
    },
    arena: {
        label: '⚔️ Arène — Arena',
        keys: [], // Pas de règles spécifiques pour Arena
    },
    enigma: {
        label: '🧪 Laboratoire — Objets Cachés & Puzzle',
        keys: [], // Pas de règles spécifiques pour Énigmes
    },
    traitor: {
        label: '🗡️ Place du Traître',
        keys: [
            'duree_instructions',
            'duree_role_reveal',
            'duree_investigation',
            'duree_debat',
            'duree_vote',
            'duree_resultat',
            'delai_invites_secondes',
            'xp_pre_victoire',
            'xp_victoire_suivante',
            'xp_defaite',
        ],
    },
    escape: {
        label: '🗝️ Escape Room',
        keys: [
            'duree_escape',
            'nb_enigmes_escape',
            'enigmes_requises_escape',
            'essais_par_enigme',
            'xp_escape_pre',
            'xp_escape_suivante',
        ],
    },
};

const REGLES_LABELS: Record<string, string> = {
    duree_instructions: 'Durée instructions (s)',
    duree_role_reveal: 'Durée révélation rôles (s)',
    duree_investigation: 'Durée enquête (s)',
    duree_debat: 'Durée débat (s)',
    duree_vote: 'Durée vote (s)',
    duree_resultat: 'Durée résultat (s)',
    delai_invites_secondes: 'Délai avant départ auto — invitation (s)',
    duree_escape: 'Escape Room — durée (s)',
    nb_enigmes_escape: 'Escape — énigmes / partie',
    enigmes_requises_escape: 'Escape — énigmes requises',
    essais_par_enigme: "Escape — essais d'équipe / énigme",
    xp_par_niveau: 'XP par niveau',
    xp_pre_victoire: 'XP Traître — 1ʳᵉ victoire',
    xp_victoire_suivante: 'XP Traître — victoires suivantes',
    xp_defaite: 'XP Traître — défaite',
    xp_escape_pre: 'XP Escape — 1ʳᵉ victoire',
    xp_escape_suivante: 'XP Escape — victoires suivantes',
};

const TABS = [
    { id: 'dashboard', label: 'Tableau de bord', icon: Shield },
    { id: 'users', label: 'Utilisateurs', icon: Users },
    { id: 'stats', label: 'Statistiques', icon: BarChart3 },
    { id: 'contenu', label: 'Contenu & IA', icon: Layers },
    { id: 'regles', label: 'Règles', icon: Settings2 },
    { id: 'feedbacks', label: 'Feedbacks', icon: MessageSquare },
    { id: 'annonces', label: 'Annonces', icon: Megaphone },
] as const;

type TabId = (typeof TABS)[number]['id'];

const FEEDBACK_TYPE_LABELS: Record<string, string> = {
    GAME_RATING: 'Note du jeu',
    GENERAL: 'Avis général',
    BUG_REPORT: 'Bug rapporté',
    SUGGESTION: 'Suggestion',
};

/** Traduit les codes d'erreur backend en message clair. */
function msgErreur(err: unknown, fallback: string): string {
    const m = err instanceof ApiError ? err.message : '';
    if (m.includes('dernier_admin')) return 'Impossible : au moins un admin doit rester actif.';
    if (m.includes('cle_inconnue')) return 'Clé de règle inconnue.';
    return err instanceof ApiError ? err.message : fallback;
}

// ---------------------------------------------------------------------------
// Petits composants partagés (style identique aux autres pages)
// ---------------------------------------------------------------------------

function Card({ children, style }: { children: ReactNode; style?: CSSProperties }) {
    return (
        <div className="mc-card" style={{ padding: '1.25rem', background: 'rgba(9, 14, 30, 0.92)', ...style }}>
            {children}
        </div>
    );
}

function Kpi({ label, value, accent }: { label: string; value: ReactNode; accent?: string }) {
    return (
        <Card style={{ padding: '1rem 1.1rem' }}>
            <div style={{ fontSize: '0.78rem', color: '#94a3b8', marginBottom: 4 }}>{label}</div>
            <div style={{ fontSize: '1.5rem', fontWeight: 800, color: accent ?? '#f8fafc' }}>{value}</div>
        </Card>
    );
}

function Badge({ children, color = '#38bdf8', title }: { children: ReactNode; color?: string; title?: string }) {
    return (
        <span title={title} style={{
            display: 'inline-block', padding: '0.15rem 0.55rem', borderRadius: 999,
            fontSize: '0.72rem', fontWeight: 700, color,
            background: 'rgba(148, 163, 184, 0.12)', border: `1px solid ${color}55`,
        }}>
            {children}
        </span>
    );
}

const inputStyle: CSSProperties = {
    background: 'rgba(15, 23, 42, 0.9)', border: '1px solid rgba(148, 163, 184, 0.25)',
    borderRadius: 8, color: '#f8fafc', padding: '0.45rem 0.65rem', fontSize: '0.85rem',
};

const thStyle: CSSProperties = {
    textAlign: 'left', padding: '0.6rem 0.75rem', color: '#94a3b8',
    fontSize: '0.75rem', textTransform: 'uppercase', letterSpacing: '0.04em',
    borderBottom: '1px solid rgba(148, 163, 184, 0.2)',
};
const tdStyle: CSSProperties = {
    padding: '0.6rem 0.75rem', color: '#e2e8f0', fontSize: '0.85rem',
    borderBottom: '1px solid rgba(148, 163, 184, 0.1)', verticalAlign: 'middle',
};

// ---------------------------------------------------------------------------
// Page principale
// ---------------------------------------------------------------------------

export function AdminPage() {
    const { isAdmin, loading: authLoading } = useAuth();
    const [tab, setTab] = useState<TabId>('dashboard');

    if (authLoading) return null;
    if (!isAdmin) return <Navigate to="/city" replace />;

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                backgroundImage: `linear-gradient(rgba(6, 10, 24, 0.88), rgba(6, 10, 24, 0.96)), url('/01_ville_fantasy_vue_generale.png')`,
                backgroundSize: 'cover',
                backgroundAttachment: 'fixed',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 1180, margin: '0 auto' }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: '1.25rem' }}>
                    <Shield size={24} color="#f5c542" />
                    <div>
                        <div style={{ color: '#f5c542', fontWeight: 700, fontSize: '0.8rem', letterSpacing: '0.06em' }}>
                            ADMINISTRATION · ACCÈS RESTREINT
                        </div>
                        <h1 style={{ margin: 0, fontSize: '1.7rem' }}>Panneau Admin Mystery City</h1>
                    </div>
                </div>

                {/* Onglets */}
                <div style={{
                    display: 'flex', gap: '0.4rem', flexWrap: 'wrap', marginBottom: '1.4rem',
                    borderBottom: '1px solid rgba(148, 163, 184, 0.2)', paddingBottom: '0.6rem',
                }}>
                    {TABS.map(({ id, label, icon: Icon }) => (
                        <button
                            key={id}
                            type="button"
                            onClick={() => setTab(id)}
                            style={{
                                display: 'inline-flex', alignItems: 'center', gap: 6,
                                padding: '0.5rem 0.9rem', borderRadius: 10, cursor: 'pointer',
                                fontWeight: 600, fontSize: '0.85rem', border: 'none',
                                background: tab === id ? 'rgba(245, 197, 66, 0.15)' : 'transparent',
                                color: tab === id ? '#f5c542' : '#94a3b8',
                                borderBottom: tab === id ? '2px solid #f5c542' : '2px solid transparent',
                            }}
                        >
                            <Icon size={15} /> {label}
                        </button>
                    ))}
                </div>

                {tab === 'dashboard' && <DashboardTab />}
                {tab === 'users' && <UsersTab />}
                {tab === 'stats' && <StatistiquesTab />}
                {tab === 'contenu' && <ContenuTab />}
                {tab === 'regles' && <ReglesTab />}
                {tab === 'feedbacks' && <FeedbacksTab />}
                {tab === 'annonces' && <AnnoncesTab />}
            </div>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Tableau de bord
// ---------------------------------------------------------------------------

function DashboardTab() {
    const [stats, setStats] = useState<AdminStats | null>(null);
    const [loading, setLoading] = useState(false);
    const [lastUpdate, setLastUpdate] = useState<Date | null>(null);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setStats(await apiFetch<AdminStats>('/admin/stats'));
            setLastUpdate(new Date());
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    // Rafraîchissement automatique toutes les 30 secondes
    useEffect(() => {
        load();
        const interval = setInterval(load, 30000);
        return () => clearInterval(interval);
    }, [load]);

    const maintenance = async () => {
        try {
            await apiFetch('/admin/maintenance', { method: 'POST' });
            toast.success('Maintenance lancée (nettoyage + alimentation IA)');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Maintenance impossible');
        }
    };

    const pct = (v?: number) => (v == null || v < 0 ? '—' : `${v.toFixed(0)}%`);
    const note = (v?: number) => (v == null ? '—' : v.toFixed(1));

    return (
        <div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: 8 }}>
                <div style={{ color: '#94a3b8', fontSize: '0.8rem' }}>
                    {lastUpdate && `Dernière mise à jour : ${lastUpdate.toLocaleTimeString('fr-FR')}`}
                </div>
                <div style={{ display: 'flex', gap: 8 }}>
                    <button type="button" className="mc-btn-secondary" onClick={maintenance} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <Bot size={15} /> Lancer la maintenance IA
                    </button>
                    <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <RefreshCw size={15} /> {loading ? 'Actualisation...' : 'Actualiser'}
                    </button>
                </div>
            </div>

            {stats?.iaDisponible === false && (
                <Card style={{ marginBottom: '1rem', border: '1px solid rgba(248, 113, 113, 0.5)' }}>
                    <span style={{ color: '#f87171', fontWeight: 600 }}>
                        ⚠ IA indisponible — le catalogue n'est plus auto-alimenté.
                    </span>
                </Card>
            )}

            <h3 style={{ color: '#f5c542', margin: '0 0 0.7rem' }}>Vue d'ensemble</h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '0.9rem', marginBottom: '1.5rem' }}>
                <Kpi label="Joueurs" value={stats?.totalUsers ?? '—'} accent="#38bdf8" />
                <Kpi label="Questions Quiz (BD)" value={stats?.totalQuestions ?? '—'} />
                <Kpi label="Questions actives" value={stats?.questionsActives ?? '—'} accent="#22c55e" />
                <Kpi label="Questions en attente (IA)" value={stats?.questionsGenereesIA ?? '—'} accent="#a78bfa" />
                <Kpi label="Objets cachés" value={stats?.totalObjetsCache ?? '—'} accent="#34d399" />
                <Kpi label="Énigmes Escape" value={stats?.totalEnigmes ?? '—'} />
                <Kpi label="Sessions" value={stats?.totalSessions ?? '—'} />
                <Kpi label="Tentatives" value={stats?.totalAttempts ?? '—'} />
                <Kpi label="Feedbacks" value={stats?.totalFeedbacks ?? '—'} />
            </div>

            <h3 style={{ color: '#f5c542', margin: '0 0 0.7rem' }}>Activité du jour</h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '0.9rem', marginBottom: '1.5rem' }}>
                <Kpi label="Parties lancées" value={stats?.partiesAujourdhui ?? '—'} />
                <Kpi label="Tentatives" value={stats?.tentativesAujourdhui ?? '—'} />
                <Kpi label="Tentatives réussies" value={stats?.tentativesReussiesAujourdhui ?? '—'} accent="#22c55e" />
            </div>

            <h3 style={{ color: '#f5c542', margin: '0 0 0.7rem' }}>Taux de réussite & avis</h3>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '0.9rem' }}>
                <Kpi label="Réussite solo" value={pct(stats?.tauxReussiteSolo)} accent="#22c55e" />
                <Kpi label="Réussite Escape" value={pct(stats?.tauxReussiteEscape)} accent="#22c55e" />
                <Kpi label="Note moyenne globale" value={note(stats?.averageRating)} accent="#f5c542" />
                <Kpi label="Note solo" value={note(stats?.averageRatingSolo)} />
                <Kpi label="Note collectif" value={note(stats?.averageRatingCollective)} />
            </div>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Utilisateurs
// ---------------------------------------------------------------------------

function UsersTab() {
    const [users, setUsers] = useState<AdminUser[]>([]);
    const [loading, setLoading] = useState(false);
    const [editId, setEditId] = useState<number | null>(null);
    const [editField, setEditField] = useState<'xp' | 'level' | 'role' | null>(null);
    const [editValue, setEditValue] = useState('');
    const [unlockUser, setUnlockUser] = useState<AdminUser | null>(null);
    const [unlockGames, setUnlockGames] = useState<string[]>([]);
    const [blockGames, setBlockGames] = useState<string[]>([]);
    const [gameStates, setGameStates] = useState<Record<string, string>>({});
    const [unlockBusy, setUnlockBusy] = useState(false);
    const [selected, setSelected] = useState<Set<number>>(new Set());
    const [bulkBusy, setBulkBusy] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setUsers(await apiFetch<AdminUser[]>('/admin/users'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => { load(); }, [load]);

    const startEdit = (u: AdminUser, field: 'xp' | 'level' | 'role') => {
        setEditId(u.id);
        setEditField(field);
        setEditValue(field === 'xp' ? String(u.totalXp ?? 0)
            : field === 'level' ? String(u.level ?? 1)
            : (u.role ?? 'USER'));
    };

    const saveEdit = async () => {
        if (editId == null || !editField) return;
        try {
            const path = editField === 'xp' ? `/admin/users/${editId}/xp`
                : editField === 'level' ? `/admin/users/${editId}/level`
                : `/admin/users/${editId}/role`;
            const body = editField === 'role' ? { role: editValue } : { [editField === 'xp' ? 'xp' : 'level']: Number(editValue) };
            await apiFetch(path, { method: 'PUT', body: JSON.stringify(body) });
            toast.success('Utilisateur mis à jour');
            setEditId(null);
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Mise à jour impossible');
        }
    };

    /** Recharge l'état réel de chaque jeu du joueur (LOCKED/AVAILABLE/COMPLETED). */
    const refreshGameStates = async (userId: number) => {
        try {
            const res = await apiFetch<{ games?: Record<string, string> }>(`/admin/users/${userId}/games`);
            setGameStates(res.games ?? {});
        } catch {
            setGameStates({});
        }
    };

    const openUnlocks = async (u: AdminUser) => {
        setUnlockUser(u);
        setUnlockGames([]);
        setBlockGames([]);
        setGameStates({});
        try {
            const [un, bl] = await Promise.all([
                apiFetch<{ games?: string[] }>(`/admin/users/${u.id}/unlocks`),
                apiFetch<{ games?: string[] }>(`/admin/users/${u.id}/blocks`),
            ]);
            setUnlockGames(un.games ?? []);
            setBlockGames(bl.games ?? []);
        } catch {
            setUnlockGames([]);
            setBlockGames([]);
        }
        refreshGameStates(u.id);
    };

    /** Applique un état à une zone : 'unlock' | 'block' | 'normal'. */
    const setZoneState = async (game: string, etat: 'unlock' | 'block' | 'normal') => {
        if (!unlockUser || unlockBusy) return;
        setUnlockBusy(true);
        try {
            if (etat === 'unlock') {
                const res = await apiFetch<{ games?: string[] }>(
                    `/admin/users/${unlockUser.id}/unlock`,
                    { method: 'POST', body: JSON.stringify({ game }) });
                setUnlockGames(res.games ?? []);
                setBlockGames((prev) => prev.filter((g) => g !== game));
                toast.success(`${game} débloqué`);
            } else if (etat === 'block') {
                const res = await apiFetch<{ games?: string[] }>(
                    `/admin/users/${unlockUser.id}/block`,
                    { method: 'POST', body: JSON.stringify({ game }) });
                setBlockGames(res.games ?? []);
                setUnlockGames((prev) => prev.filter((g) => g !== game));
                toast.success(`${game} bloqué`);
            } else {
                await Promise.all([
                    apiFetch(`/admin/users/${unlockUser.id}/unlock/${game}`, { method: 'DELETE' }),
                    apiFetch(`/admin/users/${unlockUser.id}/block/${game}`, { method: 'DELETE' }),
                ]);
                setUnlockGames((prev) => prev.filter((g) => g !== game));
                setBlockGames((prev) => prev.filter((g) => g !== game));
                toast.success(`${game} remis à la normale`);
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Action impossible');
        } finally {
            setUnlockBusy(false);
            if (unlockUser) refreshGameStates(unlockUser.id);
        }
    };

    const setAllZones = async (etat: 'unlock' | 'block' | 'normal') => {
        if (!unlockUser || unlockBusy) return;
        setUnlockBusy(true);
        try {
            if (etat === 'unlock') {
                const res = await apiFetch<{ games?: string[] }>(
                    `/admin/users/${unlockUser.id}/unlock`,
                    { method: 'POST', body: JSON.stringify({ game: 'ALL' }) });
                setUnlockGames(res.games ?? []);
                setBlockGames([]);
                toast.success('Tous les jeux débloqués');
            } else if (etat === 'block') {
                const res = await apiFetch<{ games?: string[] }>(
                    `/admin/users/${unlockUser.id}/block`,
                    { method: 'POST', body: JSON.stringify({ game: 'ALL' }) });
                setBlockGames(res.games ?? []);
                setUnlockGames([]);
                toast.success('Tous les jeux bloqués');
            } else {
                await Promise.all([
                    apiFetch(`/admin/users/${unlockUser.id}/unlock/ALL`, { method: 'DELETE' }),
                    apiFetch(`/admin/users/${unlockUser.id}/block/ALL`, { method: 'DELETE' }),
                ]);
                setUnlockGames([]);
                setBlockGames([]);
                toast.success('Tous les jeux remis à la normale');
            }
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Action impossible');
        } finally {
            setUnlockBusy(false);
            if (unlockUser) refreshGameStates(unlockUser.id);
        }
    };

    const selectableUsers = users.filter((u) => u.role !== 'ADMIN');
    const allSelected = selectableUsers.length > 0 && selectableUsers.every((u) => selected.has(u.id));

    const toggleSelect = (id: number) => {
        setSelected((prev) => {
            const next = new Set(prev);
            if (next.has(id)) next.delete(id); else next.add(id);
            return next;
        });
    };

    const toggleSelectAll = () => {
        setSelected(allSelected ? new Set() : new Set(selectableUsers.map((u) => u.id)));
    };

    const bulkRemove = async () => {
        if (selected.size === 0) return;
        if (!window.confirm(`Désactiver ${selected.size} compte(s) joueur(s) ?\n\nLes admins et les bots IA ne sont pas affectés. L'historique de jeu est conservé.`)) return;
        setBulkBusy(true);
        try {
            const res = await apiFetch<{ supprimes?: number; ignores?: number }>('/admin/users/bulk-delete', {
                method: 'POST',
                body: JSON.stringify({ ids: Array.from(selected) }),
            });
            toast.success(`${res?.supprimes ?? 0} compte(s) désactivé(s)${res?.ignores ? ` · ${res.ignores} ignoré(s)` : ''}`);
            setSelected(new Set());
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        } finally {
            setBulkBusy(false);
        }
    };

    const remove = async (u: AdminUser) => {
        if (!window.confirm(`Supprimer définitivement le compte de ${u.username ?? u.email} ?`)) return;
        try {
            await apiFetch(`/admin/users/${u.id}`, { method: 'DELETE' });
            toast.success('Compte supprimé');
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    return (
        <Card>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: 8 }}>
                <h3 style={{ margin: 0, color: '#f5c542' }}>Joueurs ({users.length})</h3>
                <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
                    {selected.size > 0 && (
                        <button
                            type="button"
                            className="mc-btn-secondary"
                            onClick={bulkRemove}
                            disabled={bulkBusy}
                            style={{ color: '#f87171', borderColor: 'rgba(248,113,113,0.5)' }}
                        >
                            {bulkBusy ? 'Suppression...' : `🗑️ Supprimer la sélection (${selected.size})`}
                        </button>
                    )}
                    <button type="button" className="mc-btn-secondary" onClick={toggleSelectAll} style={{ fontSize: '0.78rem' }}>
                        {allSelected ? 'Tout désélectionner' : 'Tout sélectionner'}
                    </button>
                    <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <RefreshCw size={15} /> Actualiser
                    </button>
                </div>
            </div>
            <p style={{ margin: '0 0 0.8rem', fontSize: '0.78rem', color: '#94a3b8' }}>
                Les admins ne peuvent pas être sélectionnés. Les bots IA qui jouent avec vous ne sont pas des comptes — ils ne sont jamais supprimés.
            </p>
            <div style={{ overflowX: 'auto' }}>
                <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                    <thead>
                        <tr>
                            <th style={{ ...thStyle, width: 36 }}>
                                <input
                                    type="checkbox"
                                    checked={allSelected}
                                    onChange={toggleSelectAll}
                                    title="Tout sélectionner"
                                    style={{ cursor: 'pointer' }}
                                />
                            </th>
                            <th style={thStyle}>#</th>
                            <th style={thStyle}>Pseudo</th>
                            <th style={thStyle}>Email</th>
                            <th style={thStyle}>Rôle</th>
                            <th style={thStyle}>Niveau</th>
                            <th style={thStyle}>XP</th>
                            <th style={thStyle}>Provider</th>
                            <th style={thStyle}>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        {users.map((u) => (
                            <tr key={u.id}>
                                <td style={tdStyle}>
                                    {u.role !== 'ADMIN' && (
                                        <input
                                            type="checkbox"
                                            checked={selected.has(u.id)}
                                            onChange={() => toggleSelect(u.id)}
                                            style={{ cursor: 'pointer' }}
                                        />
                                    )}
                                </td>
                                <td style={tdStyle}>{u.id}</td>
                                <td style={{ ...tdStyle, fontWeight: 700 }}>{u.username ?? '—'}</td>
                                <td style={tdStyle}>{u.email ?? '—'}</td>
                                <td style={tdStyle}>
                                    {editId === u.id && editField === 'role' ? (
                                        <span style={{ display: 'inline-flex', gap: 4 }}>
                                            <select value={editValue} onChange={(e) => setEditValue(e.target.value)} style={inputStyle}>
                                                <option value="USER">USER</option>
                                                <option value="ADMIN">ADMIN</option>
                                            </select>
                                            <button type="button" onClick={saveEdit} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><Check size={14} /></button>
                                            <button type="button" onClick={() => setEditId(null)} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><X size={14} /></button>
                                        </span>
                                    ) : (
                                        <Badge color={u.role === 'ADMIN' ? '#f5c542' : '#38bdf8'}>{u.role ?? 'USER'}</Badge>
                                    )}
                                </td>
                                <td style={tdStyle}>
                                    {editId === u.id && editField === 'level' ? (
                                        <span style={{ display: 'inline-flex', gap: 4 }}>
                                            <input value={editValue} onChange={(e) => setEditValue(e.target.value)} type="number" min={1} style={{ ...inputStyle, width: 70 }} />
                                            <button type="button" onClick={saveEdit} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><Check size={14} /></button>
                                            <button type="button" onClick={() => setEditId(null)} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><X size={14} /></button>
                                        </span>
                                    ) : u.level ?? 1}
                                </td>
                                <td style={tdStyle}>
                                    {editId === u.id && editField === 'xp' ? (
                                        <span style={{ display: 'inline-flex', gap: 4 }}>
                                            <input value={editValue} onChange={(e) => setEditValue(e.target.value)} type="number" min={0} style={{ ...inputStyle, width: 90 }} />
                                            <button type="button" onClick={saveEdit} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><Check size={14} /></button>
                                            <button type="button" onClick={() => setEditId(null)} className="mc-btn-secondary" style={{ padding: '0.3rem 0.5rem' }}><X size={14} /></button>
                                        </span>
                                    ) : u.totalXp ?? 0}
                                </td>
                                <td style={tdStyle}><Badge color="#a78bfa">{u.provider ?? 'LOCAL'}</Badge></td>
                                <td style={tdStyle}>
                                    <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                                        <button type="button" className="mc-btn-secondary" onClick={() => startEdit(u, 'xp')} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem' }}>XP</button>
                                        <button type="button" className="mc-btn-secondary" onClick={() => startEdit(u, 'level')} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem' }}>Niv.</button>
                                        <button type="button" className="mc-btn-secondary" onClick={() => startEdit(u, 'role')} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem' }}><UserCog size={13} /></button>
                                        <button type="button" className="mc-btn-secondary" onClick={() => openUnlocks(u)} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem' }} title="Débloquer des jeux"><Unlock size={13} /></button>
                                        <button type="button" className="mc-btn-secondary" onClick={() => remove(u)} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem', color: '#f87171' }}>
                                            <Trash2 size={13} />
                                        </button>
                                    </div>
                                </td>
                            </tr>
                        ))}
                        {users.length === 0 && (
                            <tr><td style={tdStyle} colSpan={9}>Aucun utilisateur.</td></tr>
                        )}
                    </tbody>
                </table>
            </div>

            {unlockUser && (
                <div style={{ marginTop: '1rem', padding: '1rem', borderRadius: 12, border: '1px solid rgba(245,197,66,0.35)', background: 'rgba(245,197,66,0.06)' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8, marginBottom: '0.7rem' }}>
                        <h4 style={{ margin: 0, color: '#f5c542' }}>
                            🎮 Jeux de {unlockUser.username ?? unlockUser.email}
                        </h4>
                        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                            <button type="button" className="mc-btn-secondary" onClick={() => setAllZones('unlock')} disabled={unlockBusy} style={{ fontSize: '0.75rem', padding: '0.3rem 0.6rem', color: '#4ade80' }}>
                                Tout débloquer
                            </button>
                            <button type="button" className="mc-btn-secondary" onClick={() => setAllZones('block')} disabled={unlockBusy} style={{ fontSize: '0.75rem', padding: '0.3rem 0.6rem', color: '#f87171' }}>
                                Tout bloquer
                            </button>
                            <button type="button" className="mc-btn-secondary" onClick={() => setAllZones('normal')} disabled={unlockBusy} style={{ fontSize: '0.75rem', padding: '0.3rem 0.6rem' }}>
                                Tout disponible
                            </button>
                            <button type="button" className="mc-btn-secondary" onClick={() => setUnlockUser(null)} style={{ padding: '0.3rem 0.5rem' }}><X size={14} /></button>
                        </div>
                    </div>
                    <p style={{ margin: '0 0 0.7rem', fontSize: '0.78rem', color: '#94a3b8' }}>
                        Le badge montre l'état <strong>réel</strong> du jeu pour ce joueur :
                        <strong style={{ color: '#4ade80' }}> Terminé</strong> ·
                        <strong style={{ color: '#f5c542' }}> Disponible</strong> ·
                        <strong style={{ color: '#f87171' }}> Bloqué</strong>.
                        <strong style={{ color: '#4ade80' }}> 🔓</strong> = forcer disponible ·
                        <strong style={{ color: '#f87171' }}> 🔒</strong> = forcer bloqué.
                    </p>
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(230px, 1fr))', gap: '0.5rem' }}>
                        {ZONES_DEBLOCAGE.map((z) => {
                            const estDebloque = unlockGames.includes(z.key);
                            const estBloque = blockGames.includes(z.key);
                            // État réel du jeu pour ce joueur :
                            // COMPLETED = terminé · AVAILABLE = jouable · LOCKED = bloqué
                            const statut = gameStates[z.key];
                            const libelle = statut === 'COMPLETED' ? 'Terminé'
                                : statut === 'AVAILABLE' ? 'Disponible' : 'Bloqué';
                            const styleEtat = statut === 'COMPLETED'
                                ? { border: '1px solid rgba(34,197,94,0.5)', background: 'rgba(34,197,94,0.1)' }
                                : statut === 'AVAILABLE'
                                ? { border: '1px solid rgba(245,197,66,0.5)', background: 'rgba(245,197,66,0.1)' }
                                : { border: '1px solid rgba(248,113,113,0.55)', background: 'rgba(248,113,113,0.12)' };
                            const couleurTexte = statut === 'COMPLETED' ? '#4ade80'
                                : statut === 'AVAILABLE' ? '#f5c542' : '#fca5a5';
                            return (
                                <div
                                    key={z.key}
                                    style={{
                                        display: 'flex', alignItems: 'center', gap: 8,
                                        padding: '0.55rem 0.8rem', borderRadius: 10,
                                        ...styleEtat,
                                        fontSize: '0.82rem', fontWeight: 600, color: couleurTexte,
                                    }}
                                >
                                    <span style={{ flex: 1, minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{z.label}</span>
                                    <span style={{ fontSize: '0.68rem', opacity: 0.85, flexShrink: 0 }}>
                                        {libelle}
                                    </span>
                                    <button
                                        type="button"
                                        onClick={() => setZoneState(z.key, estDebloque ? 'normal' : 'unlock')}
                                        disabled={unlockBusy}
                                        title={estDebloque ? 'Remettre normal' : 'Débloquer ce jeu'}
                                        style={{
                                            background: estDebloque ? 'rgba(34,197,94,0.3)' : 'rgba(148,163,184,0.15)',
                                            border: '1px solid rgba(34,197,94,0.4)', borderRadius: 8,
                                            color: estDebloque ? '#4ade80' : '#94a3b8',
                                            cursor: 'pointer', padding: '0.25rem 0.45rem', display: 'flex',
                                        }}
                                    >
                                        <Unlock size={14} />
                                    </button>
                                    <button
                                        type="button"
                                        onClick={() => setZoneState(z.key, estBloque ? 'normal' : 'block')}
                                        disabled={unlockBusy}
                                        title={estBloque ? 'Remettre normal' : 'Bloquer ce jeu'}
                                        style={{
                                            background: estBloque ? 'rgba(248,113,113,0.3)' : 'rgba(148,163,184,0.15)',
                                            border: '1px solid rgba(248,113,113,0.4)', borderRadius: 8,
                                            color: estBloque ? '#f87171' : '#94a3b8',
                                            cursor: 'pointer', padding: '0.25rem 0.45rem', display: 'flex',
                                        }}
                                    >
                                        <Lock size={14} />
                                    </button>
                                </div>
                            );
                        })}
                    </div>
                </div>
            )}
        </Card>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Questions
// ---------------------------------------------------------------------------

function QuestionsTab({ types }: { types?: string[] } = {}) {
    const [questions, setQuestions] = useState<AdminQuestion[]>([]);
    const [challenges, setChallenges] = useState<ChallengeOption[]>([]);
    const [category, setCategory] = useState('');
    const [active, setActive] = useState('true'); // défaut : actives = celles utilisées dans les jeux
    const [challengeFilter, setChallengeFilter] = useState('');
    const [loading, setLoading] = useState(false);
    const [genChallenge, setGenChallenge] = useState('');
    const [genCategory, setGenCategory] = useState('SCIENCES');
    const [generating, setGenerating] = useState(false);
    // Stock de secours actuel pour le défi/catégorie choisis — affiché
    // AVANT de générer, la génération ne produit que le manque.
    const [reserve, setReserve] = useState<{ stock: number; cible: number } | null>(null);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const qs = new URLSearchParams();
            if (category) qs.set('category', category);
            // 'pending' = vraie file de modération (inactives IA jamais
            // jouées) — distinct de active=false qui inclut l'historique.
            if (active === 'pending') qs.set('attente', 'true');
            else if (active) qs.set('active', active);
            const suffix = qs.toString() ? `?${qs}` : '';
            setQuestions(await apiFetch<AdminQuestion[]>(`/admin/questions${suffix}`));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, [category, active]);

    const loadReserve = useCallback(async () => {
        if (!genChallenge) { setReserve(null); return; }
        try {
            const qs = new URLSearchParams({ challengeId: genChallenge });
            if (genCategory) qs.set('category', genCategory);
            const data = await apiFetch<{ stock?: number }>(`/admin/questions/reserve?${qs}`);
            setReserve({ stock: data?.stock ?? 0, cible: CIBLE_RESERVE });
        } catch { setReserve(null); }
    }, [genChallenge, genCategory]);

    // Recharge la réserve quand le défi/catégorie de génération change.
    useEffect(() => { void loadReserve(); }, [loadReserve]);

    useEffect(() => { load(); }, [load]);

    // Défis utilisables pour la génération IA : seuls QUIZ et ENIGME
    // lisent la table questions — Memory et Arène sont des jeux de
    // score sans contenu textuel, générer pour eux serait inutile.
    useEffect(() => {
        let cancelled = false;
        (async () => {
            try {
                const all = await Promise.all(LOCATIONS.map((loc) =>
                    apiFetch<ChallengeOption[]>(`/solo/challenges?location=${loc}&level=1`)
                        .catch(() => [] as ChallengeOption[])));
                const flat = all.flat()
                    .filter((c) => c && c.id != null
                        && (!types || types.includes(c.type ?? '')));
                const seen = new Set<number>();
                const uniq = flat.filter((c) => (seen.has(c.id) ? false : (seen.add(c.id), true)));
                if (!cancelled) {
                    setChallenges(uniq);
                    if (uniq.length > 0) setGenChallenge(String(uniq[0].id));
                }
            } catch { /* silencieux : le select restera vide */ }
        })();
        return () => { cancelled = true; };
        // types : tableau module-level stable, pas besoin de dep
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const generate = async () => {
        if (!genChallenge) { toast.error('Choisis un défi'); return; }
        setGenerating(true);
        try {
            const res = await apiFetch<{ created?: number; purgees?: number; stock?: number; cible?: number; message?: string }>('/admin/questions/generate-ia', {
                method: 'POST',
                body: JSON.stringify({
                    challengeId: Number(genChallenge),
                    count: 5,
                    cible: CIBLE_RESERVE,
                    category: genCategory || undefined,
                }),
            });
            const purgees = res?.purgees ?? 0;
            if ((res?.created ?? 0) === 0) {
                toast.info(`Réserve déjà suffisante (${res?.stock ?? '?'}/${res?.cible ?? CIBLE_RESERVE}) — rien à générer.`);
            } else {
                toast.success(`${res?.created} question(s) générée(s) — réserve ${res?.stock ?? '?'}/${res?.cible ?? CIBLE_RESERVE}` +
                    (purgees > 0 ? ` · ${purgees} ancienne(s) inactives auto-supprimée(s)` : ''));
            }
            // Le tableau n'affiche que la nouvelle fournée en attente —
            // le reste du stock reste en BD, hors de cette vue.
            setActive('pending');
            load();
            loadReserve();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Génération impossible');
        } finally {
            setGenerating(false);
        }
    };

    // Efface définitivement les questions inactives jamais jouées
    // (questions IA générées puis écartées — sinon elles s'accumulent).
    const purgeInactive = async () => {
        setGenerating(true);
        try {
            const res = await apiFetch<{ supprimees?: number }>('/admin/questions/purge-inactive', {
                method: 'POST', body: '{}',
            });
            toast.success(`${res?.supprimees ?? 0} question(s) inactive(s) supprimée(s)`);
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Purge impossible');
        } finally {
            setGenerating(false);
        }
    };

    const toggleActive = async (q: AdminQuestion) => {
        try {
            await apiFetch(`/admin/questions/${q.id}/active`, {
                method: 'PUT', body: JSON.stringify({ active: !q.active }),
            });
            // Mise à jour locale : la ligne reste visible avec son nouveau badge
            setQuestions((prev) => prev.map((x) => x.id === q.id ? { ...x, active: !q.active } : x));
        } catch (err) {
            toast.error(msgErreur(err, 'Action impossible'));
        }
    };

    const remove = async (q: AdminQuestion) => {
        try {
            await apiFetch(`/admin/questions/${q.id}`, { method: 'DELETE' });
            toast.success('Question désactivée');
            load();
        } catch (err) {
            toast.error(msgErreur(err, 'Action impossible'));
        }
    };

    // Questions limitées aux types de défis demandés (ex. QUIZ pour la
    // Bibliothèque) — les questions de défis sans jeu réel sont masquées.
    const questionsVisibles = questions.filter((q) =>
        !types || types.includes(q.challenge?.type ?? ''));

    return (
        <div>
            <Card style={{ marginBottom: '1rem', borderColor: 'rgba(56,189,248,0.35)' }}>
                <p style={{ margin: '0 0 0.5rem', fontSize: '0.85rem', color: '#cbd5e1', lineHeight: 1.55 }}>
                    <strong>📚 Quiz de la Bibliothèque</strong> — le seul jeu à QCM.
                    En partie, l'IA génère les questions <strong>à la volée</strong> — elles ne sont jamais stockées.
                </p>
                <p style={{ margin: '0 0 0.35rem', fontSize: '0.82rem', color: '#f5c542' }}>Ce que tu peux faire ici (réserve de secours — utilisée seulement si l'IA est KO) :</p>
                <p style={{ margin: 0, fontSize: '0.82rem', color: '#cbd5e1', lineHeight: 1.6 }}>
                    Avant que l'IA tombe, tu peux <strong>générer des questions par IA maintenant</strong> → elles sont
                    <strong> stockées en BD</strong> → utilisées après <strong>si l'IA ne travaille plus</strong>.
                </p>
            </Card>
            <Card style={{ marginBottom: '1rem' }}>
                <h3 style={{ margin: '0 0 0.8rem', color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Sparkles size={17} /> Génération IA de Questions (Quiz Bibliothèque)
                </h3>
                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', alignItems: 'center' }}>
                    <select value={genChallenge} onChange={(e) => setGenChallenge(e.target.value)} style={inputStyle}>
                        {challenges.map((c) => (
                            <option key={c.id} value={c.id}>{c.title ?? `Défi #${c.id}`} ({c.location})</option>
                        ))}
                    </select>
                    <select value={genCategory} onChange={(e) => setGenCategory(e.target.value)} style={inputStyle}>
                        {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
                    </select>
                    <button type="button" className="mc-btn-secondary" onClick={generate} disabled={generating}>
                        {generating ? 'Génération...' : 'Générer le manque'}
                    </button>
                    <span title="Questions utilisables en secours (actives + en attente non jouées) pour la catégorie choisie"
                        style={{ fontSize: '0.85rem', fontWeight: 700, color: '#38bdf8', padding: '0.3rem 0.7rem', borderRadius: 8, border: '1px solid rgba(56,189,248,0.4)', background: 'rgba(56,189,248,0.08)' }}>
                        Réserve : {reserve ? `${reserve.stock}/${reserve.cible}` : '…'}
                    </span>
                    <button
                        type="button"
                        className="mc-btn-secondary"
                        onClick={purgeInactive}
                        disabled={generating}
                        title="Efface définitivement les questions inactives jamais jouées"
                        style={{ color: '#f87171' }}
                    >
                        🗑️ Vider les inactives
                    </button>
                    <span style={{ fontSize: '0.78rem', color: '#94a3b8' }}>
                        Génère seulement le manque vers {CIBLE_RESERVE} questions de réserve (max 5/appel) — le reste reste en BD ; les nouvelles apparaissent dans « En attente ».
                    </span>
                </div>
            </Card>

            <Card>
                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', alignItems: 'center', marginBottom: '1rem' }}>
                    <h3 style={{ margin: 0, color: '#f5c542', flex: 1 }}>Questions ({questionsVisibles.length})</h3>
                    <select value={challengeFilter} onChange={(e) => setChallengeFilter(e.target.value)} style={inputStyle} title="Filtrer par défi">
                        <option value="">Tous les défis</option>
                        {challenges.map((c) => (
                            <option key={c.id} value={String(c.id)}>{c.title ?? `Défi #${c.id}`}</option>
                        ))}
                    </select>
                    <select value={category} onChange={(e) => setCategory(e.target.value)} style={inputStyle}>
                        <option value="">Toutes catégories</option>
                        {CATEGORIES.map((c) => <option key={c} value={c}>{c}</option>)}
                    </select>
                    <select value={active} onChange={(e) => setActive(e.target.value)} style={inputStyle}>
                        <option value="">Tous états</option>
                        <option value="true">Actives</option>
                        <option value="pending">En attente</option>
                    </select>
                    <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                        <RefreshCw size={15} />
                    </button>
                </div>
                <div style={{ overflowX: 'auto' }}>
                    <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                        <thead>
                            <tr>
                                <th style={thStyle}>#</th>
                                <th style={thStyle}>Question</th>
                                <th style={thStyle}>Catégorie</th>
                                <th style={thStyle}>Difficulté</th>
                                <th style={thStyle}>Défi</th>
                                <th style={thStyle}>État</th>
                                <th style={thStyle}>Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            {questionsVisibles
                                .filter((q) => !challengeFilter || String(q.challenge?.id) === challengeFilter)
                                .map((q) => (
                                <tr key={q.id}>
                                    <td style={tdStyle}>{q.id}</td>
                                    <td style={{ ...tdStyle, maxWidth: 380 }}>
                                        <div style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={q.questionText}>
                                            {q.questionText ?? '—'}
                                        </div>
                                    </td>
                                    <td style={tdStyle}><Badge>{q.category ?? '—'}</Badge></td>
                                    <td style={tdStyle}>{q.difficulty ?? '—'}</td>
                                    <td style={tdStyle}>{q.challenge?.title ?? '—'}</td>
                                    <td style={tdStyle}>
                                        <Badge color={q.active ? '#22c55e' : '#f59e0b'} title={q.active ? 'Dans la réserve de secours' : 'En attente de ta décision : Activer ou Supprimer'}>{q.active ? 'Active' : 'En attente'}</Badge>
                                        {q.origine === 'GENEREE_IA' && (
                                            <span title="Générée par IA via l'espace admin">
                                                <Badge color="#a78bfa">IA</Badge>
                                            </span>
                                        )}
                                    </td>
                                    <td style={tdStyle}>
                                        <div style={{ display: 'flex', gap: 4 }}>
                                            <button type="button" className="mc-btn-secondary" onClick={() => toggleActive(q)} style={{ padding: '0.25rem 0.6rem', fontSize: '0.75rem' }}>
                                                {q.active ? 'Désactiver' : 'Activer'}
                                            </button>
                                            <button type="button" className="mc-btn-secondary" onClick={() => remove(q)} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem', color: '#f87171' }}>
                                                <Trash2 size={13} />
                                            </button>
                                        </div>
                                    </td>
                                </tr>
                            ))}
                            {questionsVisibles.length === 0 && (
                                <tr><td style={tdStyle} colSpan={7}>{loading ? 'Chargement...' : 'Aucune question.'}</td></tr>
                            )}
                        </tbody>
                    </table>
                </div>
            </Card>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Énigmes Escape Room
// ---------------------------------------------------------------------------

function EnigmesTab() {
    const [enigmes, setEnigmes] = useState<AdminEnigme[]>([]);
    const [active, setActive] = useState('true'); // défaut : actives = celles du jeu
    const [loading, setLoading] = useState(false);
    const [genCount, setGenCount] = useState('3');
    const [generating, setGenerating] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const suffix = active ? `?active=${active}` : '';
            setEnigmes(await apiFetch<AdminEnigme[]>(`/admin/enigmes${suffix}`));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, [active]);

    useEffect(() => { load(); }, [load]);

    const generate = async () => {
        setGenerating(true);
        try {
            const res = await apiFetch<{ created?: number }>('/admin/enigmes/generate-ia', {
                method: 'POST', body: JSON.stringify({ count: Number(genCount) || 3 }),
            });
            toast.success(`${res?.created ?? 0} énigme(s) générée(s) — en attente de modération`);
            setActive('false');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Génération impossible');
        } finally {
            setGenerating(false);
        }
    };

    const toggleActive = async (e: AdminEnigme) => {
        try {
            await apiFetch(`/admin/enigmes/${e.id}/active`, {
                method: 'PUT', body: JSON.stringify({ active: !e.active }),
            });
            setEnigmes((prev) => prev.map((x) => x.id === e.id ? { ...x, active: !e.active } : x));
        } catch (err) {
            toast.error(msgErreur(err, 'Action impossible'));
        }
    };

    const remove = async (e: AdminEnigme) => {
        try {
            await apiFetch(`/admin/enigmes/${e.id}`, { method: 'DELETE' });
            toast.success('Énigme désactivée');
            load();
        } catch (err) {
            toast.error(msgErreur(err, 'Action impossible'));
        }
    };

    return (
        <div>
            <Card style={{ marginBottom: '1rem', borderColor: 'rgba(56,189,248,0.35)' }}>
                <p style={{ margin: '0 0 0.5rem', fontSize: '0.85rem', color: '#cbd5e1', lineHeight: 1.55 }}>
                    <strong>🗝️ Escape Room</strong> — jeu coopératif : les joueurs résolvent des énigmes pour s'échapper.
                    En partie, l'IA génère les énigmes <strong>à la volée</strong> — nouvelles à chaque partie.
                </p>
                <p style={{ margin: '0 0 0.35rem', fontSize: '0.82rem', color: '#f5c542' }}>Ce que tu peux faire ici (catalogue de secours — utilisé seulement si l'IA est KO) :</p>
                <p style={{ margin: 0, fontSize: '0.82rem', color: '#cbd5e1', lineHeight: 1.6 }}>
                    Avant que l'IA tombe, tu peux <strong>générer des énigmes par IA maintenant</strong> → elles sont
                    <strong> stockées en BD</strong> → utilisées après <strong>si l'IA ne travaille plus</strong>.
                </p>
            </Card>
            <Card style={{ marginBottom: '1rem' }}>
                <h3 style={{ margin: '0 0 0.8rem', color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Sparkles size={17} /> Générer des énigmes de secours (IA → BD)
                </h3>
                <div style={{ display: 'flex', gap: '0.6rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    <input value={genCount} onChange={(e) => setGenCount(e.target.value)} type="number" min={1} max={10} style={{ ...inputStyle, width: 80 }} title="Nombre (max 10)" />
                    <button type="button" className="mc-btn-secondary" onClick={generate} disabled={generating}>
                        {generating ? 'Génération...' : 'Générer'}
                    </button>
                    <span style={{ fontSize: '0.78rem', color: '#94a3b8' }}>
                        Elles rejoignent la réserve BD (inactives) — utilisées en jeu uniquement si l'IA est KO.
                    </span>
                </div>
            </Card>

            <Card>
                <div style={{ display: 'flex', gap: '0.6rem', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap' }}>
                    <h3 style={{ margin: 0, color: '#f5c542', flex: 1 }}>Énigmes ({enigmes.length})</h3>
                    <select value={active} onChange={(e) => setActive(e.target.value)} style={inputStyle}>
                        <option value="">Toutes</option>
                        <option value="true">Actives</option>
                        <option value="false">En attente</option>
                    </select>
                    <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                        <RefreshCw size={15} />
                    </button>
                </div>
                <div style={{ overflowX: 'auto' }}>
                    <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                        <thead>
                            <tr>
                                <th style={thStyle}>#</th>
                                <th style={thStyle}>Titre</th>
                                <th style={thStyle}>Indice</th>
                                <th style={thStyle}>Solution</th>
                                <th style={thStyle}>État</th>
                                <th style={thStyle}>Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            {enigmes.map((e) => (
                                <tr key={e.id}>
                                    <td style={tdStyle}>{e.id}</td>
                                    <td style={{ ...tdStyle, fontWeight: 700 }}>{e.title ?? '—'}</td>
                                    <td style={{ ...tdStyle, maxWidth: 260, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={e.clueText ?? ''}>
                                        {e.clueText ?? '—'}
                                    </td>
                                    <td style={{ ...tdStyle, maxWidth: 200, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={e.solution ?? ''}>
                                        {e.solution ?? '—'}
                                    </td>
                                    <td style={tdStyle}>
                                        <Badge color={e.active ? '#22c55e' : '#f59e0b'} title={e.active ? 'Dans la réserve de secours' : 'En attente de ta décision : Activer ou Supprimer'}>{e.active ? 'Active' : 'En attente'}</Badge>
                                    </td>
                                    <td style={tdStyle}>
                                        <div style={{ display: 'flex', gap: 4 }}>
                                            <button type="button" className="mc-btn-secondary" onClick={() => toggleActive(e)} style={{ padding: '0.25rem 0.6rem', fontSize: '0.75rem' }}>
                                                {e.active ? 'Désactiver' : 'Activer'}
                                            </button>
                                            <button type="button" className="mc-btn-secondary" onClick={() => remove(e)} style={{ padding: '0.25rem 0.5rem', fontSize: '0.75rem', color: '#f87171' }}>
                                                <Trash2 size={13} />
                                            </button>
                                        </div>
                                    </td>
                                </tr>
                            ))}
                            {enigmes.length === 0 && (
                                <tr><td style={tdStyle} colSpan={6}>{loading ? 'Chargement...' : 'Aucune énigme.'}</td></tr>
                            )}
                        </tbody>
                    </table>
                </div>
            </Card>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Statistiques par jeu
// ---------------------------------------------------------------------------

interface GameStat {
    type: string;
    parties: number;
    partiesTerminees: number;
    joueursUniques: number;
    tentatives: number;
    reussites: number;
    tauxReussite: number;
    roundsTotal: number;
    roundsJoues: number;
    victoiresInnocents: number;
    victoiresTraitors: number;
    victoiresEscape: number;
    echecsEscape: number;
}

const JEU_LABELS: Record<string, string> = {
    QUIZ: '📚 Quiz',
    MEMORY: '🌲 Memory',
    ENIGME: '🧪 Objets Cachés & Puzzle',
    ARENE: '⚔️ Arène',
    TRAITOR: '🗡️ Traître',
    ESCAPE_ROOM: '🗝️ Escape Room',
};

function StatistiquesTab() {
    const [stats, setStats] = useState<GameStat[]>([]);
    const [loading, setLoading] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setStats(await apiFetch<GameStat[]>('/admin/stats/games'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        load();
        const interval = setInterval(load, 30000);
        return () => clearInterval(interval);
    }, [load]);

    const top = stats.length > 0 ? stats[0] : null;
    const totalParties = stats.reduce((s, g) => s + (g.parties || 0), 0);
    const totalTentatives = stats.reduce((s, g) => s + (g.tentatives || 0), 0);
    const totalJoueurs = stats.reduce((s, g) => s + (g.joueursUniques || 0), 0);

    return (
        <div>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: 8 }}>
                <h3 style={{ margin: 0, color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                    <BarChart3 size={17} /> Statistiques par jeu
                </h3>
                <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                    <RefreshCw size={15} /> Actualiser
                </button>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: '0.9rem', marginBottom: '1.2rem' }}>
                <Kpi label="Salons multijoueur" value={totalParties} accent="#38bdf8" />
                <Kpi label="Tentatives solo" value={totalTentatives} />
                <Kpi label="Joueurs uniques" value={totalJoueurs} />
                {top && (top.parties + top.tentatives) > 0 && (
                    <Kpi label="Jeu le plus joué" value={JEU_LABELS[top.type] ?? top.type} accent="#f5c542" />
                )}
            </div>

            <Card>
                <p style={{ margin: '0 0 0.8rem', fontSize: '0.8rem', color: '#94a3b8' }}>
                    « Salons créés » = parties multijoueur lancées (Traître, Escape Room) · « Tentatives » = parties solo (Quiz, Memory, Arène, Objets Cachés & Puzzle).
                    « Joueurs gagnés / échoués » = résultats gagnés ou perdus : camps vainqueurs et évasions en collectif, tentatives réussies ou ratées en solo · « Rounds » = manches jouées.
                </p>
                <div style={{ overflowX: 'auto' }}>
                    <table style={{ width: '100%', borderCollapse: 'collapse' }}>
                        <thead>
                            <tr>
                                <th style={thStyle}>Jeu</th>
                                <th style={thStyle}>Salons créés</th>
                                <th style={thStyle}>Rounds</th>
                                <th style={thStyle}>Joueurs gagnés / échoués</th>
                                <th style={thStyle}>Tentatives</th>
                                <th style={thStyle}>Taux réussite</th>
                                <th style={thStyle}>Popularité</th>
                            </tr>
                        </thead>
                        <tbody>
                            {stats.map((g, i) => {
                                const activite = (g.parties || 0) + (g.tentatives || 0);
                                const max = Math.max(...stats.map((s) => (s.parties || 0) + (s.tentatives || 0)), 1);
                                const pct = Math.round((activite / max) * 100);
                                const estCollectif = g.type === 'TRAITOR' || g.type === 'ESCAPE_ROOM';
                                return (
                                    <tr key={g.type} style={i === 0 && activite > 0 ? { background: 'rgba(245,197,66,0.07)' } : undefined}>
                                        <td style={{ ...tdStyle, fontWeight: 700 }}>
                                            {JEU_LABELS[g.type] ?? g.type}
                                            {i === 0 && activite > 0 && <Trophy size={13} color="#f5c542" style={{ marginLeft: 6, verticalAlign: -2 }} />}
                                        </td>
                                        <td style={tdStyle}>{g.parties || 0}</td>
                                        <td style={tdStyle}>
                                            {estCollectif && (g.roundsJoues || 0) > 0 ? (
                                                <span title={`${g.roundsJoues} rounds joués sur ${g.roundsTotal} prévus`}>
                                                    {g.roundsJoues}
                                                    <span style={{ color: '#64748b', fontSize: '0.72rem' }}>/{g.roundsTotal || '?'}</span>
                                                </span>
                                            ) : '—'}
                                        </td>
                                        <td style={{ ...tdStyle, fontSize: '0.78rem' }}>
                                            {g.type === 'TRAITOR' && ((g.victoiresInnocents || 0) + (g.victoiresTraitors || 0)) > 0 ? (
                                                <span>
                                                    <span style={{ color: '#4ade80' }}>Innocents {g.victoiresInnocents || 0}</span>
                                                    {' · '}
                                                    <span style={{ color: '#f87171' }}>Traîtres {g.victoiresTraitors || 0}</span>
                                                </span>
                                            ) : g.type === 'ESCAPE_ROOM' && ((g.victoiresEscape || 0) + (g.echecsEscape || 0)) > 0 ? (
                                                <span>
                                                    <span style={{ color: '#4ade80' }}>Évasions {g.victoiresEscape || 0}</span>
                                                    {' · '}
                                                    <span style={{ color: '#f87171' }}>Échecs {g.echecsEscape || 0}</span>
                                                </span>
                                            ) : !estCollectif && (g.tentatives || 0) > 0 ? (
                                                <span>
                                                    <span style={{ color: '#4ade80' }}>Gagnées {g.reussites || 0}</span>
                                                    {' · '}
                                                    <span style={{ color: '#f87171' }}>Perdues {Math.max(0, (g.tentatives || 0) - (g.reussites || 0))}</span>
                                                </span>
                                            ) : '—'}
                                        </td>
                                        <td style={tdStyle}>{g.tentatives || 0}</td>
                                        <td style={tdStyle}>
                                            {g.tauxReussite >= 0 ? `${g.tauxReussite.toFixed(0)} %` : '—'}
                                        </td>
                                        <td style={tdStyle}>
                                            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                                                <div style={{ flex: 1, height: 8, borderRadius: 4, background: 'rgba(148,163,184,0.2)', overflow: 'hidden' }}>
                                                    <div style={{ width: `${pct}%`, height: '100%', background: 'linear-gradient(90deg,#38bdf8,#f5c542)' }} />
                                                </div>
                                                <span style={{ fontSize: '0.75rem', color: '#94a3b8', minWidth: 30 }}>{pct} %</span>
                                            </div>
                                        </td>
                                    </tr>
                                );
                            })}
                            {stats.length === 0 && (
                                <tr><td style={tdStyle} colSpan={7}>{loading ? 'Chargement...' : 'Aucune donnée.'}</td></tr>
                            )}
                        </tbody>
                    </table>
                </div>
            </Card>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Contenu & IA (questions + énigmes, tous les jeux)
// ---------------------------------------------------------------------------

// ---------------------------------------------------------------------------
// Section : Objets Cachés (Laboratoire) — catalogue emoji géré en BD
// ---------------------------------------------------------------------------

interface ObjetCacheItem {
    id: number;
    emoji?: string;
    nom?: string;
}

function ObjetsCacheTab() {
    const [items, setItems] = useState<ObjetCacheItem[]>([]);
    const [loading, setLoading] = useState(false);
    const [emoji, setEmoji] = useState('');
    const [nom, setNom] = useState('');
    const [busy, setBusy] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setItems(await apiFetch<ObjetCacheItem[]>('/admin/objets-cache'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => { load(); }, [load]);

    const add = async () => {
        if (!emoji.trim() || !nom.trim()) { toast.error('Émoji et nom requis'); return; }
        setBusy(true);
        try {
            await apiFetch('/admin/objets-cache', {
                method: 'POST',
                body: JSON.stringify({ emoji: emoji.trim(), nom: nom.trim() }),
            });
            setEmoji(''); setNom('');
            toast.success('Objet ajouté au catalogue');
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Ajout impossible');
        } finally {
            setBusy(false);
        }
    };

    const remove = async (item: ObjetCacheItem) => {
        try {
            await apiFetch(`/admin/objets-cache/${item.id}`, { method: 'DELETE' });
            setItems((prev) => prev.filter((x) => x.id !== item.id));
            toast.success('Objet retiré du catalogue');
        } catch (err) {
            toast.error(msgErreur(err, 'Suppression impossible'));
        }
    };

    return (
        <div>
            <Card style={{ marginBottom: '1rem', borderColor: 'rgba(56,189,248,0.35)' }}>
                <p style={{ margin: '0 0 0.5rem', fontSize: '0.85rem', color: '#cbd5e1', lineHeight: 1.55 }}>
                    <strong>🧪 Objets Cachés & Puzzle</strong> — le joueur cherche des objets emoji cachés sur la scène
                    puis reconstitue un puzzle.
                    En partie, l'IA invente <strong>un thème + les 10 objets à cacher</strong> — nouveau à chaque partie.
                </p>
                <p style={{ margin: '0 0 0.35rem', fontSize: '0.82rem', color: '#f5c542' }}>Ce que tu peux faire ici (catalogue de secours — utilisé seulement si l'IA est KO) :</p>
                <p style={{ margin: 0, fontSize: '0.82rem', color: '#cbd5e1', lineHeight: 1.6 }}>
                    Tu peux <strong>ajouter des objets maintenant</strong> → ils sont <strong>stockés en BD</strong> →
                    utilisés après <strong>si l'IA ne travaille plus</strong> (le jeu en pioche 10).
                </p>
            </Card>
            <Card style={{ marginBottom: '1rem' }}>
                <h3 style={{ margin: '0 0 0.8rem', color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Sparkles size={17} /> Ajouter un objet au catalogue
                </h3>
                <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', alignItems: 'center' }}>
                    <input value={emoji} onChange={(e) => setEmoji(e.target.value)} placeholder="Émoji (ex: 🧪)" style={{ ...inputStyle, width: 90 }} maxLength={8} />
                    <input value={nom} onChange={(e) => setNom(e.target.value)} placeholder="Nom (ex: fiole)" style={{ ...inputStyle, width: 220 }} maxLength={100} />
                    <button type="button" className="mc-btn-secondary" onClick={add} disabled={busy}>
                        {busy ? 'Ajout...' : '+ Ajouter'}
                    </button>
                    <span style={{ fontSize: '0.78rem', color: '#94a3b8' }}>{items.length} objet(s) dans le catalogue</span>
                </div>
            </Card>
            <Card>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem' }}>
                    {items.map((item) => (
                        <span key={item.id} style={{
                            display: 'inline-flex', alignItems: 'center', gap: 6,
                            padding: '0.3rem 0.6rem', borderRadius: 999,
                            background: 'rgba(148,163,184,0.12)', border: '1px solid rgba(148,163,184,0.3)',
                            fontSize: '0.85rem',
                        }}>
                            <span style={{ fontSize: '1.1rem' }}>{item.emoji}</span>
                            <span>{item.nom}</span>
                            <button type="button" onClick={() => remove(item)} title="Retirer"
                                style={{ background: 'none', border: 'none', color: '#f87171', cursor: 'pointer', padding: 0, display: 'inline-flex' }}>
                                <Trash2 size={13} />
                            </button>
                        </span>
                    ))}
                    {!loading && items.length === 0 && (
                        <span style={{ color: '#94a3b8', fontSize: '0.85rem' }}>
                            Catalogue vide — le jeu utilise le catalogue de secours intégré.
                        </span>
                    )}
                    {loading && <span style={{ color: '#94a3b8', fontSize: '0.85rem' }}>Chargement...</span>}
                </div>
            </Card>
        </div>
    );
}

function ContenuTab() {
    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1.5rem' }}>
            <Card style={{ borderColor: 'rgba(245,197,66,0.3)' }}>
                <p style={{ margin: '0 0 0.5rem', fontSize: '0.9rem', color: '#f5c542', fontWeight: 600 }}>
                    ⚠ Ce que tu gères ici = le contenu de SECOURS en BD — jamais le contenu principal des parties.
                </p>
                <div style={{ display: 'flex', gap: '0.8rem', flexWrap: 'wrap', fontSize: '0.82rem', lineHeight: 1.6 }}>
                    <div style={{ flex: 1, minWidth: 240, background: 'rgba(52,211,153,0.08)', border: '1px solid rgba(52,211,153,0.3)', borderRadius: 8, padding: '0.6rem 0.8rem' }}>
                        <strong style={{ color: '#34d399' }}>En jeu (cas normal)</strong><br />
                        <span style={{ color: '#cbd5e1' }}>Au lancement de chaque partie, <strong>l'IA génère le contenu à la volée</strong> : questions du Quiz, objets cachés, énigmes de l'Escape Room, thème Memory… → <strong>rien n'est stocké en BD</strong>, chaque partie est différente.</span>
                    </div>
                    <div style={{ flex: 1, minWidth: 240, background: 'rgba(245,197,66,0.08)', border: '1px solid rgba(245,197,66,0.3)', borderRadius: 8, padding: '0.6rem 0.8rem' }}>
                        <strong style={{ color: '#f5c542' }}>Si l'IA est KO</strong><br />
                        <span style={{ color: '#cbd5e1' }}>Le jeu bascule sur <strong>ce que tu gères dans cette page</strong> : les questions/objets/énigmes <strong>ACTIFS en BD</strong> sont piochés à la place. Les <strong>inactifs</strong> attendent ta décision : <strong>Activer</strong> ou <strong>Supprimer</strong>.</span>
                    </div>
                </div>
            </Card>
            <div>
                <h3 style={{ color: '#f5c542', margin: '0 0 0.6rem', display: 'flex', alignItems: 'center', gap: 8 }}>
                    📚 Bibliothèque — Quiz Culture G <span style={{ fontSize: '0.75rem', color: '#94a3b8', fontWeight: 400 }}>(questions de secours)</span>
                </h3>
                <QuestionsTab types={TYPES_QUIZ} />
            </div>
            <div>
                <h3 style={{ color: '#f5c542', margin: '0 0 0.6rem', display: 'flex', alignItems: 'center', gap: 8 }}>
                    🧪 Laboratoire — Objets Cachés & Puzzle <span style={{ fontSize: '0.75rem', color: '#94a3b8', fontWeight: 400 }}>(objets de secours)</span>
                </h3>
                <ObjetsCacheTab />
            </div>
            <div>
                <h3 style={{ color: '#f5c542', margin: '0 0 0.6rem', display: 'flex', alignItems: 'center', gap: 8 }}>
                    🗝️ Escape Room <span style={{ fontSize: '0.75rem', color: '#94a3b8', fontWeight: 400 }}>(énigmes de secours)</span>
                </h3>
                <EnigmesTab />
            </div>
            <Card style={{ borderColor: 'rgba(148,163,184,0.2)' }}>
                <p style={{ margin: '0 0 0.35rem', fontSize: '0.8rem', color: '#94a3b8', lineHeight: 1.55 }}>
                    <strong>Jeux 100% automatiques</strong> — rien à gérer, le système génère tout en partie :
                </p>
                <ul style={{ margin: 0, paddingLeft: '1.2rem', fontSize: '0.8rem', color: '#94a3b8', lineHeight: 1.6 }}>
                    <li>🌲 <strong>Forêt — Memory</strong> : l'IA invente un thème + les paires de cartes à chaque partie</li>
                    <li>⚔️ <strong>Arène</strong> : réflexes chronométrés, score calculé automatiquement</li>
                    <li>🗡️ <strong>Traître</strong> : rôles et phases distribués automatiquement aux joueurs</li>
                </ul>
            </Card>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Règles de jeu
// ---------------------------------------------------------------------------

interface AdminChallengeRegle {
    id: number;
    title: string;
    type: string;
    location: string | null;
    timeLimit: number | null;
    passingScore: number | null;
    xpReward: number | null;
    active: boolean;
    sortOrder: number;
}

/** Jeux proposés dans le sélecteur des règles. */
const JEUX_REGLES: { key: string; label: string; type?: string; location?: string }[] = [
    { key: 'quiz', label: '📚 Quiz — Bibliothèque', type: 'QUIZ', location: 'BIBLIOTHEQUE' },
    { key: 'memory', label: '🌲 Memory — Forêt', type: 'MEMORY', location: 'FORET' },
    { key: 'enigma', label: '🧪 Objets Cachés & Puzzle — Laboratoire', type: 'ENIGME', location: 'LABORATOIRE' },
    { key: 'arena', label: '⚔️ Arène', type: 'ARENA', location: 'ARENE' },
    { key: 'traitor', label: '🗡️ Traître' },
    { key: 'escape', label: '🗝️ Escape Room' },
    { key: 'general', label: '⚙️ Général' },
];

const CLES_TRAITRE = new Set(REGLES_PAR_JEU.traitor.keys);
const CLES_ESCAPE = new Set(REGLES_PAR_JEU.escape.keys);
const PREFIXES_JEUX = ['quiz_', 'memory_', 'enigma_', 'arena_', 'traitor_', 'escape_', 'general_'];

function ReglesTab() {
    const [regles, setRegles] = useState<Record<string, number>>({});
    const [challenges, setChallenges] = useState<AdminChallengeRegle[]>([]);
    const [loading, setLoading] = useState(false);
    const [saving, setSaving] = useState(false);
    const [selectedJeu, setSelectedJeu] = useState<string>('quiz');
    const [newRegleCle, setNewRegleCle] = useState('');
    const [newRegleValeur, setNewRegleValeur] = useState('');
    const [draft, setDraft] = useState({ timeLimit: '', passingScore: '', xpReward: '' });
    const [savingChallenge, setSavingChallenge] = useState(false);

    const jeuCourant = JEUX_REGLES.find((j) => j.key === selectedJeu);
    const estParametres = !jeuCourant?.type;
    const prefixJeu = `${selectedJeu}_`;

    const challengeLie = jeuCourant?.type
        ? challenges.find((c) => c.type === jeuCourant.type && c.location === jeuCourant.location)
        : undefined;

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const [data, chs] = await Promise.all([
                apiFetch<Record<string, unknown>>('/admin/regles'),
                apiFetch<AdminChallengeRegle[]>('/admin/challenges'),
            ]);
            const numeric: Record<string, number> = {};
            for (const [k, v] of Object.entries(data ?? {})) {
                if (typeof v === 'number') numeric[k] = v;
            }
            setRegles(numeric);
            setChallenges(Array.isArray(chs) ? chs : []);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => { load(); }, [load]);

    // Synchronise le brouillon quand le jeu sélectionné change
    useEffect(() => {
        if (challengeLie) {
            setDraft({
                timeLimit: challengeLie.timeLimit != null ? String(challengeLie.timeLimit) : '',
                passingScore: challengeLie.passingScore != null ? String(challengeLie.passingScore) : '',
                xpReward: challengeLie.xpReward != null ? String(challengeLie.xpReward) : '',
            });
        }
    }, [selectedJeu, challenges]); // eslint-disable-line react-hooks/exhaustive-deps

    const save = async () => {
        setSaving(true);
        try {
            await apiFetch('/admin/regles', { method: 'PUT', body: JSON.stringify(regles) });
            toast.success('Règles mises à jour — effet immédiat sur les prochaines parties');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Sauvegarde impossible');
        } finally {
            setSaving(false);
        }
    };

    const saveChallenge = async () => {
        if (!challengeLie) return;
        setSavingChallenge(true);
        try {
            const body: Record<string, number> = {};
            if (draft.timeLimit !== '') body.timeLimit = Number(draft.timeLimit);
            if (draft.passingScore !== '') body.passingScore = Number(draft.passingScore);
            if (draft.xpReward !== '') body.xpReward = Number(draft.xpReward);
            await apiFetch(`/admin/challenges/${challengeLie.id}`, { method: 'PUT', body: JSON.stringify(body) });
            toast.success(`Règles de « ${challengeLie.title} » enregistrées`);
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Sauvegarde impossible');
        } finally {
            setSavingChallenge(false);
        }
    };

    const set = (cle: string, v: string) =>
        setRegles((prev) => ({ ...prev, [cle]: Number(v) }));

    const addRegle = async () => {
        if (!newRegleCle.trim() || !newRegleValeur.trim()) {
            toast.error('Clé et valeur requises');
            return;
        }
        let cle = newRegleCle.trim().toLowerCase().replace(/\s+/g, '_');
        if (!cle.startsWith(prefixJeu)) cle = prefixJeu + cle;
        const valeur = Number(newRegleValeur);
        if (isNaN(valeur) || valeur < 0) {
            toast.error('Valeur invalide (nombre positif requis)');
            return;
        }
        try {
            await apiFetch('/admin/regles', {
                method: 'PUT',
                body: JSON.stringify({ [cle]: valeur }),
            });
            setRegles(prev => ({ ...prev, [cle]: valeur }));
            setNewRegleCle('');
            setNewRegleValeur('');
            toast.success(`Règle « ${cle} » ajoutée`);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Ajout impossible');
        }
    };

    const removeRegle = async (cle: string) => {
        if (!confirm(`Supprimer la règle « ${cle} » ? (la valeur par défaut sera utilisée)`)) return;
        try {
            await apiFetch(`/admin/regles/${encodeURIComponent(cle)}`, { method: 'DELETE' });
            load();
            toast.success(`Règle « ${cle} » réinitialisée`);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    // Règles intégrées du jeu sélectionné (paramètres globales Traître/Éscape/Général)
    const filteredRegles = Object.entries(regles).filter(([key]) => {
        if (selectedJeu === 'traitor') return CLES_TRAITRE.has(key);
        if (selectedJeu === 'escape') return CLES_ESCAPE.has(key);
        if (selectedJeu === 'general') {
            return !CLES_TRAITRE.has(key) && !CLES_ESCAPE.has(key)
                && !PREFIXES_JEUX.some((p) => key.startsWith(p));
        }
        return false;
    });

    // Règles personnalisées du jeu sélectionné (clés préfixées <jeu>_...)
    const reglesPerso = Object.entries(regles).filter(([key]) => key.startsWith(prefixJeu));
    const labelCle = (cle: string) => cle.startsWith(prefixJeu) ? cle.slice(prefixJeu.length) : cle;

    const champsChallenge: { key: keyof typeof draft; label: string; hint: string }[] = [
        { key: 'timeLimit', label: 'Durée limite (secondes)', hint: '0 = pas de limite' },
        { key: 'passingScore', label: 'Score requis pour réussir', hint: 'Quiz : 60 % automatique selon le nombre de questions' },
        { key: 'xpReward', label: 'XP gagné en réussissant', hint: 'ex : 50' },
    ];

    return (
        <div>
            <Card>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: 8 }}>
                    <h3 style={{ margin: 0, color: '#f5c542' }}>Règles par jeu (effet immédiat)</h3>
                    <div style={{ display: 'flex', gap: 8 }}>
                        <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                            <RefreshCw size={15} />
                        </button>
                        <button type="button" className="mc-btn-secondary" onClick={save} disabled={saving}>
                            {saving ? 'Enregistrement...' : 'Enregistrer'}
                        </button>
                    </div>
                </div>

                {/* Liste déroulante des jeux */}
                <div style={{ marginBottom: '1rem' }}>
                    <label style={{ display: 'block', fontSize: '0.8rem', color: '#94a3b8', marginBottom: 4 }}>
                        Choisir le jeu
                    </label>
                    <select
                        value={selectedJeu}
                        onChange={(e) => setSelectedJeu(e.target.value)}
                        style={{ ...inputStyle, minWidth: 280 }}
                    >
                        {JEUX_REGLES.map((j) => (
                            <option key={j.key} value={j.key}>{j.label}</option>
                        ))}
                    </select>
                </div>

                {estParametres ? (
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '0.8rem' }}>
                            {filteredRegles.map(([cle, valeur]) => (
                                <div key={cle} style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: '0.82rem', color: '#cbd5e1' }}>
                                    <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                                        <span>{REGLES_LABELS[cle] ?? cle}</span>
                                        <button
                                            type="button"
                                            onClick={() => removeRegle(cle)}
                                            style={{
                                                background: 'none', border: 'none', cursor: 'pointer',
                                                color: '#f87171', padding: '0.2rem',
                                            }}
                                            title="Supprimer cette règle"
                                        >
                                            <Trash2 size={14} />
                                        </button>
                                    </label>
                                    <input
                                        type="number"
                                        value={valeur ?? ''}
                                        onChange={(e) => set(cle, e.target.value)}
                                        style={inputStyle}
                                    />
                                    <span style={{ fontSize: '0.7rem', color: '#64748b' }}>{cle}</span>
                                </div>
                            ))}
                            {filteredRegles.length === 0 && (
                                <p style={{ color: '#94a3b8', gridColumn: '1 / -1' }}>
                                    Aucune règle intégrée pour ce jeu.
                                </p>
                            )}
                        </div>
                ) : (
                    /* Règles propres au défi solo (défi = challenges en BDD) */
                    <div>
                        {challengeLie ? (
                            <>
                                <p style={{ margin: '0 0 0.8rem', fontSize: '0.8rem', color: '#94a3b8' }}>
                                    Défi « {challengeLie.title} » — ces valeurs sont utilisées directement par le jeu.
                                </p>
                                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '0.8rem', marginBottom: '1rem' }}>
                                    {champsChallenge.map((c) => (
                                        <div key={c.key} style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: '0.82rem', color: '#cbd5e1' }}>
                                            <label>{c.label}</label>
                                            <input
                                                type="number"
                                                min={0}
                                                value={draft[c.key]}
                                                onChange={(e) => setDraft((d) => ({ ...d, [c.key]: e.target.value }))}
                                                style={inputStyle}
                                            />
                                            <span style={{ fontSize: '0.7rem', color: '#64748b' }}>{c.hint}</span>
                                        </div>
                                    ))}
                                </div>
                                <button type="button" className="mc-btn-secondary" onClick={saveChallenge} disabled={savingChallenge}>
                                    {savingChallenge ? 'Enregistrement...' : 'Enregistrer les règles du jeu'}
                                </button>
                            </>
                        ) : (
                            <p style={{ color: '#94a3b8' }}>
                                Aucun défi actif trouvé pour ce jeu. Créez-le dans l'onglet Contenu &amp; IA.
                            </p>
                        )}
                    </div>
                )}

                {/* Ajouter une règle pour ce jeu */}
                <div style={{ marginTop: '1.2rem', paddingTop: '1rem', borderTop: '1px solid rgba(148,163,184,0.2)' }}>
                    <h4 style={{ margin: '0 0 0.6rem', color: '#f5c542', fontSize: '0.9rem' }}>
                        Règles de « {jeuCourant?.label ?? ''} »
                    </h4>
                    <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '0.8rem', flexWrap: 'wrap' }}>
                        <input
                            value={newRegleCle}
                            onChange={(e) => setNewRegleCle(e.target.value)}
                            placeholder="Nom de la règle (ex: bonus_vitesse)"
                            style={{ ...inputStyle, flex: '1 1 200px' }}
                        />
                        <input
                            value={newRegleValeur}
                            onChange={(e) => setNewRegleValeur(e.target.value)}
                            placeholder="Valeur (ex: 60)"
                            type="number"
                            min={0}
                            style={{ ...inputStyle, flex: '0 0 120px' }}
                        />
                        <button type="button" className="mc-btn-secondary" onClick={addRegle}>
                            + Ajouter
                        </button>
                    </div>
                    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '0.8rem' }}>
                        {reglesPerso.map(([cle, valeur]) => (
                            <div key={cle} style={{ display: 'flex', flexDirection: 'column', gap: 4, fontSize: '0.82rem', color: '#cbd5e1' }}>
                                <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                                    <span>{REGLES_LABELS[labelCle(cle)] ?? labelCle(cle)}</span>
                                    <button
                                        type="button"
                                        onClick={() => removeRegle(cle)}
                                        style={{ background: 'none', border: 'none', cursor: 'pointer', color: '#f87171', padding: '0.2rem' }}
                                        title="Supprimer cette règle"
                                    >
                                        <Trash2 size={14} />
                                    </button>
                                </label>
                                <input
                                    type="number"
                                    value={valeur ?? ''}
                                    onChange={(e) => set(cle, e.target.value)}
                                    style={inputStyle}
                                />
                                <span style={{ fontSize: '0.7rem', color: '#64748b' }}>{labelCle(cle)}</span>
                            </div>
                        ))}
                        {reglesPerso.length === 0 && (
                            <p style={{ color: '#94a3b8', gridColumn: '1 / -1', margin: 0 }}>
                                Aucune règle personnalisée pour ce jeu — ajoutez-en une ci-dessus.
                            </p>
                        )}
                    </div>
                </div>
            </Card>
        </div>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Feedbacks
// ---------------------------------------------------------------------------

function FeedbacksTab() {
    const [feedbacks, setFeedbacks] = useState<AdminFeedback[]>([]);
    const [loading, setLoading] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setFeedbacks(await apiFetch<AdminFeedback[]>('/admin/feedbacks'));
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => { load(); }, [load]);

    const remove = async (f: AdminFeedback) => {
        try {
            await apiFetch(`/admin/feedbacks/${f.id}`, { method: 'DELETE' });
            toast.success('Feedback supprimé');
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    return (
        <Card>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
                <h3 style={{ margin: 0, color: '#f5c542' }}>Avis joueurs ({feedbacks.length})</h3>
                <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                    <RefreshCw size={15} />
                </button>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
                {feedbacks.map((f) => (
                    <div key={f.id} style={{
                        display: 'flex', justifyContent: 'space-between', gap: 12, alignItems: 'flex-start',
                        padding: '0.85rem 1rem', borderRadius: 12,
                        background: 'rgba(15, 23, 42, 0.85)', border: '1px solid rgba(148, 163, 184, 0.2)',
                    }}>
                        <div style={{ minWidth: 0 }}>
                            <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
                                {f.rating != null && (
                                    <span style={{ color: '#f5c542', fontSize: '0.95rem', letterSpacing: 1 }} title={`${f.rating}/5`}>
                                        {'★'.repeat(f.rating)}{'☆'.repeat(Math.max(0, 5 - f.rating))}
                                    </span>
                                )}
                                <Badge>{f.gameMode ?? '—'}</Badge>
                                <Badge color="#a78bfa">
                                    {FEEDBACK_TYPE_LABELS[f.feedbackType ?? ''] ?? f.feedbackType ?? '—'}
                                    {f.feedbackType === 'GAME_RATING' && f.rating != null ? ` ${f.rating}/5` : ''}
                                </Badge>
                                <span style={{ fontSize: '0.78rem', color: '#94a3b8' }}>
                                    {f.user?.username ?? 'Anonyme'} · {f.createdAt ? new Date(f.createdAt).toLocaleDateString('fr-FR') : ''}
                                </span>
                            </div>
                            {f.comment && (
                                <p style={{ margin: '0.4rem 0 0', color: '#cbd5e1', fontSize: '0.88rem' }}>{f.comment}</p>
                            )}
                        </div>
                        <button type="button" className="mc-btn-secondary" onClick={() => remove(f)} style={{ padding: '0.3rem 0.5rem', color: '#f87171', flexShrink: 0 }}>
                            <Trash2 size={14} />
                        </button>
                    </div>
                ))}
                {feedbacks.length === 0 && (
                    <p style={{ color: '#94a3b8', margin: 0 }}>{loading ? 'Chargement...' : 'Aucun feedback.'}</p>
                )}
            </div>
        </Card>
    );
}

// ---------------------------------------------------------------------------
// Onglet : Annonces admin (créer, lister, supprimer)
// ---------------------------------------------------------------------------

function AnnoncesTab() {
    const [notifications, setNotifications] = useState<AdminNotification[]>([]);
    const [loading, setLoading] = useState(false);
    const [title, setTitle] = useState('');
    const [message, setMessage] = useState('');
    const [actionUrl, setActionUrl] = useState('');
    const [cible, setCible] = useState<'TOUS' | 'USER'>('TOUS');
    const [userId, setUserId] = useState('');
    const [sending, setSending] = useState(false);
    const [showForm, setShowForm] = useState(false);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const data = await apiFetch<AdminNotification[]>('/notifications');
            setNotifications(Array.isArray(data) ? data : []);
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Chargement impossible');
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => { load(); }, [load]);

    const send = async () => {
        if (!title.trim()) { toast.error('Titre requis'); return; }
        if (cible === 'USER' && !userId.trim()) { toast.error("Entre l'ID du joueur cible"); return; }
        setSending(true);
        try {
            const res = await apiFetch<{ envoyees?: number }>('/admin/notifications', {
                method: 'POST',
                body: JSON.stringify({
                    title: title.trim(),
                    message: message.trim() || undefined,
                    actionUrl: actionUrl.trim() || undefined,
                    cible,
                    userId: cible === 'USER' && userId.trim() ? Number(userId) : undefined,
                }),
            });
            toast.success(`Annonce envoyée à ${res?.envoyees ?? 0} joueur(s)`);
            setTitle(''); setMessage(''); setActionUrl(''); setUserId(''); setCible('TOUS');
            setShowForm(false);
            load();
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Envoi impossible');
        } finally {
            setSending(false);
        }
    };

    const remove = async (id: number) => {
        if (!confirm('Supprimer cette annonce ?')) return;
        try {
            await apiFetch(`/admin/notifications/${id}`, { method: 'DELETE' });
            setNotifications(prev => prev.filter(n => n.id !== id));
            toast.success('Annonce supprimée');
        } catch (err) {
            toast.error(err instanceof ApiError ? err.message : 'Suppression impossible');
        }
    };

    return (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
            <Card>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: 8 }}>
                    <h3 style={{ margin: 0, color: '#f5c542', display: 'flex', alignItems: 'center', gap: 8 }}>
                        <Bell size={17} /> Envoyer les Annonces aux joueurs
                    </h3>
                    <div style={{ display: 'flex', gap: 8 }}>
                        <button type="button" className="mc-btn-secondary" onClick={load} disabled={loading}>
                            <RefreshCw size={15} />
                        </button>
                        <button type="button" className="mc-btn-secondary" onClick={() => setShowForm(!showForm)}>
                            {showForm ? 'Fermer' : 'Nouvelle annonce'}
                        </button>
                    </div>
                </div>

                {showForm && (
                    <div style={{ padding: '1rem', borderRadius: 12, background: 'rgba(15, 23, 42, 0.85)', border: '1px solid rgba(148, 163, 184, 0.2)', marginBottom: '1rem' }}>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
                            <input value={title} onChange={(e) => setTitle(e.target.value)} placeholder="Titre *" style={inputStyle} maxLength={200} />
                            <textarea value={message} onChange={(e) => setMessage(e.target.value)} placeholder="Message (optionnel)" rows={3} style={{ ...inputStyle, resize: 'vertical' }} />
                            <input value={actionUrl} onChange={(e) => setActionUrl(e.target.value)} placeholder="Lien d'action (optionnel, ex. /city)" style={inputStyle} />
                            <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', alignItems: 'center' }}>
                                <label style={{ fontSize: '0.8rem', color: '#94a3b8' }}>Destinataires :</label>
                                <select value={cible} onChange={(e) => setCible(e.target.value as 'TOUS' | 'USER')} style={{ ...inputStyle, width: 'auto' }}>
                                    <option value="TOUS">Tous les joueurs</option>
                                    <option value="USER">Un joueur précis</option>
                                </select>
                                {cible === 'USER' && (
                                    <input value={userId} onChange={(e) => setUserId(e.target.value)} placeholder="ID utilisateur" style={{ ...inputStyle, width: 140 }} type="number" min={1} />
                                )}
                            </div>
                            <button type="button" className="mc-btn-secondary" onClick={send} disabled={sending} style={{ alignSelf: 'flex-start' }}>
                                {sending ? 'Envoi...' : "Envoyer l'annonce"}
                            </button>
                        </div>
                    </div>
                )}

                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.7rem' }}>
                    {notifications.map((n) => (
                        <div key={n.id} style={{
                            display: 'flex', justifyContent: 'space-between', gap: 12, alignItems: 'flex-start',
                            padding: '0.85rem 1rem', borderRadius: 12,
                            background: 'rgba(15, 23, 42, 0.85)', border: '1px solid rgba(148, 163, 184, 0.2)',
                        }}>
                            <div style={{ minWidth: 0 }}>
                                <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
                                    <span style={{ color: '#f5c542', fontWeight: 700 }}>{n.title}</span>
                                    {n.type === 'SYSTEM'
                                        ? <Badge color="#38bdf8">Système</Badge>
                                        : <Badge color="#f5c542">Annonce</Badge>}
                                    {n.isRead && <Badge color="#94a3b8">Lue</Badge>}
                                </div>
                                {n.message && (
                                    <p style={{ margin: '0.4rem 0 0', color: '#cbd5e1', fontSize: '0.88rem' }}>{n.message}</p>
                                )}
                                <div style={{ display: 'flex', gap: 8, alignItems: 'center', marginTop: '0.4rem', fontSize: '0.78rem', color: '#94a3b8' }}>
                                    {n.type === 'SYSTEM'
                                        ? <span>→ Système</span>
                                        : <span>→ Annonce joueurs</span>}
                                    {n.actionUrl && <span>· <a href={n.actionUrl} style={{ color: '#38bdf8' }}>Lien</a></span>}
                                    {n.createdAt && <span>· {new Date(n.createdAt).toLocaleDateString('fr-FR')}</span>}
                                </div>
                            </div>
                            <button type="button" className="mc-btn-secondary" onClick={() => remove(n.id)} style={{ padding: '0.3rem 0.5rem', color: '#f87171', flexShrink: 0 }}>
                                <Trash2 size={14} />
                            </button>
                        </div>
                    ))}
                    {notifications.length === 0 && (
                        <p style={{ color: '#94a3b8', margin: 0 }}>{loading ? 'Chargement...' : 'Aucune annonce.'}</p>
                    )}
                </div>
            </Card>
        </div>
    );
}
