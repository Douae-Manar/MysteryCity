import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Compass, Sparkles, ShieldAlert, KeyRound } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function HomePage() {
    const { user } = useAuth();

    return (
        <div style={{ maxWidth: 1200, margin: '0 auto', padding: '2.5rem 1.25rem' }}>
            <div
                className="mc-card"
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(300px, 1fr))',
                    gap: '2rem',
                    padding: '2rem',
                    alignItems: 'center',
                }}
            >
                <motion.div
                    initial={{ opacity: 0, y: 18 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ duration: 0.45 }}
                >
                    <div
                        style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 6,
                            padding: '0.35rem 0.8rem',
                            borderRadius: 999,
                            background: 'rgba(245, 197, 66, 0.14)',
                            border: '1px solid rgba(245, 197, 66, 0.35)',
                            color: '#f5c542',
                            fontSize: '0.82rem',
                            fontWeight: 600,
                            marginBottom: '1rem',
                        }}
                    >
                        <Sparkles size={14} /> Une ville. Des énigmes. Une progression.
                    </div>

                    <h1 style={{ fontSize: '2.5rem', lineHeight: 1.15, margin: '0 0 1rem' }}>
                        Explorez <span style={{ color: '#f5c542' }}>Mystery City</span>
                    </h1>

                    <p style={{ color: '#cbd5e1', lineHeight: 1.65, margin: '0 0 1.75rem', fontSize: '1.02rem' }}>
                        Débloquez les lieux de la ville, relevez des défis solo renouvelés à chaque partie, démasquez
                        les traîtres entre amis ou contre l&apos;IA, et coopérez dans l&apos;Escape Room pour gagner de
                        l&apos;XP et grimper au classement.
                    </p>

                    <div style={{ display: 'flex', gap: '0.9rem', flexWrap: 'wrap' }}>
                        {user ? (
                            <Link to="/city" className="mc-btn" style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                                <Compass size={18} /> Entrer dans la ville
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
                </motion.div>

                <motion.div
                    initial={{ opacity: 0, scale: 0.96 }}
                    animate={{ opacity: 1, scale: 1 }}
                    transition={{ duration: 0.5 }}
                    style={{ textAlign: 'center' }}
                >
                    <img
                        src="/images/02_accueil_fille_chateau.png"
                        alt="Mystery City"
                        style={{
                            width: '100%',
                            maxHeight: 440,
                            objectFit: 'cover',
                            borderRadius: 14,
                            border: '1px solid rgba(245, 197, 66, 0.3)',
                        }}
                    />
                </motion.div>
            </div>

            <div
                style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))',
                    gap: '1.25rem',
                    marginTop: '1.75rem',
                }}
            >
                <div className="mc-card" style={{ padding: '1.35rem' }}>
                    <Compass color="#f5c542" size={24} />
                    <h3 style={{ margin: '0.7rem 0 0.4rem' }}>Niveau 1 · Explorer (Solo)</h3>
                    <p style={{ color: '#94a3b8', margin: 0, fontSize: '0.92rem', lineHeight: 1.5 }}>
                        Quiz, Memory, Énigmes logiques et Arène chronométrée dans la Bibliothèque, la Forêt, le
                        Laboratoire et l&apos;Arène.
                    </p>
                </div>

                <div className="mc-card" style={{ padding: '1.35rem' }}>
                    <ShieldAlert color="#f5c542" size={24} />
                    <h3 style={{ margin: '0.7rem 0 0.4rem' }}>Niveau 2 · Le Traître</h3>
                    <p style={{ color: '#94a3b8', margin: 0, fontSize: '0.92rem', lineHeight: 1.5 }}>
                        6 à 10 joueurs (humains ou IA) : enquêtez, débattez dans le chat et votez pour exclure les
                        traîtres.
                    </p>
                </div>

                <div className="mc-card" style={{ padding: '1.35rem' }}>
                    <KeyRound color="#f5c542" size={24} />
                    <h3 style={{ margin: '0.7rem 0 0.4rem' }}>Niveau 3 · Escape Room</h3>
                    <p style={{ color: '#94a3b8', margin: 0, fontSize: '0.92rem', lineHeight: 1.5 }}>
                        3 à 5 joueurs : combinez vos indices privés et résolvez les énigmes avant la fin du chrono.
                    </p>
                </div>
            </div>
        </div>
    );
}