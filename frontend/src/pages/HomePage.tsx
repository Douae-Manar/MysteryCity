import { Link } from 'react-router-dom';
import {
    ArrowRight,
    BookOpen,
    Brain,
    KeyRound,
    ShieldAlert,
    Sparkles,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function HomePage() {
    const { user } = useAuth();

    return (
        <div style={{ maxWidth: 1180, margin: '0 auto', padding: '2.5rem 1.25rem 3.5rem' }}>
            {/* Hero principal */}
            <section
                className="mc-card"
                style={{
                    padding: '2.4rem',
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))',
                    gap: '2.25rem',
                    alignItems: 'center',
                    marginBottom: '2.25rem',
                }}
            >
                <div>
                    <div
                        style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 7,
                            padding: '0.35rem 0.85rem',
                            borderRadius: 999,
                            background: 'rgba(245, 197, 66, 0.14)',
                            border: '1px solid rgba(245, 197, 66, 0.35)',
                            color: '#f5c542',
                            fontSize: '0.82rem',
                            fontWeight: 700,
                            marginBottom: '1rem',
                        }}
                    >
                        <Sparkles size={14} /> Apprendre autrement. Explorer. Progresser.
                    </div>

                    <h1
                        style={{
                            margin: '0 0 0.85rem',
                            fontSize: 'clamp(2rem, 3.6vw, 2.75rem)',
                            lineHeight: 1.18,
                        }}
                    >
                        Explorez <span style={{ color: '#f5c542' }}>Mystery City</span>
                    </h1>

                    <p
                        style={{
                            margin: '0 0 1.65rem',
                            color: '#cbd5e1',
                            fontSize: '1.02rem',
                            lineHeight: 1.65,
                        }}
                    >
                        Une ville interactive conçue pour <strong>apprendre en s&apos;amusant</strong> :
                        choisissez librement les domaines que vous voulez maîtriser en solo,
                        développez votre raisonnement face au Traître et renforcez votre
                        communication dans l&apos;Escape Room coopérative.
                    </p>

                    <div style={{ display: 'flex', gap: '0.85rem', flexWrap: 'wrap' }}>
                        {user ? (
                            <Link
                                to="/city"
                                className="mc-btn"
                                style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}
                            >
                                Entrer dans la ville <ArrowRight size={17} />
                            </Link>
                        ) : (
                            <>
                                <Link to="/login" className="mc-btn">
                                    Se connecter
                                </Link>
                                <Link to="/register" className="mc-btn-secondary">
                                    Créer un compte
                                </Link>
                            </>
                        )}
                    </div>
                </div>

                <div
                    style={{
                        borderRadius: 16,
                        overflow: 'hidden',
                        border: '1px solid rgba(245, 197, 66, 0.28)',
                        boxShadow: '0 14px 36px rgba(0, 0, 0, 0.45)',
                    }}
                >
                    <img
                        src="/images/02_hero_illustration_accueil.png"
                        alt="Illustration Mystery City"
                        style={{
                            width: '100%',
                            height: '100%',
                            maxHeight: 330,
                            objectFit: 'cover',
                            display: 'block',
                        }}
                    />
                </div>
            </section>

            {/* Section pédagogique : Apprendre de différentes manières */}
            <section style={{ marginBottom: '2rem' }}>
                <div style={{ marginBottom: '1.25rem' }}>
                    <h2 style={{ margin: '0 0 0.35rem', fontSize: '1.55rem' }}>
                        Une pédagogie <span style={{ color: '#f5c542' }}>active &amp; variée</span>
                    </h2>
                    <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.96rem' }}>
                        Chaque lieu de Mystery City mobilise une manière différente d&apos;apprendre et de progresser.
                    </p>
                </div>

                <div
                    style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))',
                        gap: '1.2rem',
                    }}
                >
                    {/* Carte 1 : Solo */}
                    <div className="mc-card" style={{ padding: '1.4rem' }}>
                        <div
                            style={{
                                width: 42,
                                height: 42,
                                borderRadius: 12,
                                background: 'rgba(56, 189, 248, 0.14)',
                                display: 'flex',
                                alignItems: 'center',
                                justifyContent: 'center',
                                marginBottom: '0.9rem',
                            }}
                        >
                            <BookOpen size={21} color="#38bdf8" />
                        </div>
                        <h3 style={{ margin: '0 0 0.45rem', fontSize: '1.12rem' }}>
                            Défis Solo · Savoirs sur mesure
                        </h3>
                        <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.92rem', lineHeight: 1.55 }}>
                            Choisissez librement vos thématiques (programmation, langues, culture générale,
                            sciences...) et apprenez par des quiz dynamiques, du memory, des énigmes et
                            des défis chronométrés.
                        </p>
                    </div>

                    {/* Carte 2 : Le Traître */}
                    <div className="mc-card" style={{ padding: '1.4rem' }}>
                        <div
                            style={{
                                width: 42,
                                height: 42,
                                borderRadius: 12,
                                background: 'rgba(245, 197, 66, 0.14)',
                                display: 'flex',
                                alignItems: 'center',
                                justifyContent: 'center',
                                marginBottom: '0.9rem',
                            }}
                        >
                            <ShieldAlert size={21} color="#f5c542" />
                        </div>
                        <h3 style={{ margin: '0 0 0.45rem', fontSize: '1.12rem' }}>
                            Le Traître · Raisonnement &amp; Esprit critique
                        </h3>
                        <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.92rem', lineHeight: 1.55 }}>
                            Apprenez à analyser les indices, repérer les contradictions, déduire et
                            argumenter vos hypothèses face à d&apos;autres joueurs ou à l&apos;IA.
                        </p>
                    </div>

                    {/* Carte 3 : Escape Room */}
                    <div className="mc-card" style={{ padding: '1.4rem' }}>
                        <div
                            style={{
                                width: 42,
                                height: 42,
                                borderRadius: 12,
                                background: 'rgba(139, 92, 246, 0.16)',
                                display: 'flex',
                                alignItems: 'center',
                                justifyContent: 'center',
                                marginBottom: '0.9rem',
                            }}
                        >
                            <KeyRound size={21} color="#a78bfa" />
                        </div>
                        <h3 style={{ margin: '0 0 0.45rem', fontSize: '1.12rem' }}>
                            Escape Room · Communication &amp; Coopération
                        </h3>
                        <p style={{ margin: 0, color: '#94a3b8', fontSize: '0.92rem', lineHeight: 1.55 }}>
                            Travaillez en équipe, partagez vos indices privés, écoutez les autres et
                            coordonnez vos efforts pour résoudre les énigmes collectives.
                        </p>
                    </div>
                </div>
            </section>

            {/* Bandeau de progression */}
            <section
                className="mc-card"
                style={{
                    padding: '1.35rem 1.65rem',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    flexWrap: 'wrap',
                    gap: '1rem',
                }}
            >
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.85rem' }}>
                    <Brain size={24} color="#f5c542" />
                    <div>
                        <strong style={{ display: 'block', fontSize: '1rem' }}>
                            Une progression étape par étape
                        </strong>
                        <span style={{ color: '#94a3b8', fontSize: '0.9rem' }}>
                            Chaque lieu débloqué vous fait passer de la découverte individuelle à la déduction puis à la coopération.
                        </span>
                    </div>
                </div>

                <Link
                    to={user ? '/city' : '/register'}
                    className="mc-btn"
                    style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}
                >
                    {user ? 'Continuer l’aventure' : 'Commencer à apprendre'} <ArrowRight size={16} />
                </Link>
            </section>
        </div>
    );
}