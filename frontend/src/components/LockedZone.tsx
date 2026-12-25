import { Link } from 'react-router-dom';
import { ArrowLeft, Lock, MapPin } from 'lucide-react';

interface LockedZoneProps {
    title: string;
    subtitle: string;
    accentColor: string;
    /** Lieu précédent à terminer pour débloquer (ex. « Quiz de la Bibliothèque »). */
    prerequisite?: string;
    /** true = rendu nu (carte seule), pour intégration dans une page existante. */
    embedded?: boolean;
}

export function LockedZone({ title, subtitle, accentColor, prerequisite, embedded }: LockedZoneProps) {
    const card = (
        <div className="mc-card" style={{ padding: '3rem 2rem', textAlign: 'center', background: 'rgba(9,14,30,0.92)' }}>
            <div
                style={{
                    width: 76,
                    height: 76,
                    margin: '0 auto 1rem',
                    borderRadius: '50%',
                    background: 'rgba(148,163,184,0.12)',
                    border: '1px solid rgba(148,163,184,0.35)',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                }}
            >
                <Lock size={34} color="#94a3b8" />
            </div>
            <h1 style={{ margin: '0 0 0.5rem', fontSize: '1.6rem' }}>{title} verrouillé</h1>
            <p style={{ color: '#cbd5e1', margin: '0 0 1.25rem', lineHeight: 1.55 }}>
                {subtitle}
                {prerequisite ? (
                    <>
                        {' '}Terminez d&apos;abord <strong style={{ color: accentColor }}>{prerequisite}</strong>.
                    </>
                ) : null}
            </p>
            <Link to="/city" className="mc-btn" style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
                <MapPin size={16} /> Retour à la carte de la ville
            </Link>
        </div>
    );

    if (embedded) return card;

    return (
        <div
            style={{
                minHeight: 'calc(100vh - 64px)',
                background: 'linear-gradient(160deg, rgba(10,14,30,0.97), rgba(16,10,26,0.97))',
                padding: '1.75rem 1.25rem 3rem',
            }}
        >
            <div style={{ maxWidth: 720, margin: '0 auto' }}>
                <div style={{ marginBottom: '1.25rem' }}>
                    <Link
                        to="/city"
                        style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: accentColor, fontWeight: 600 }}
                    >
                        <ArrowLeft size={16} /> Retour à la ville
                    </Link>
                </div>
                {card}
            </div>
        </div>
    );
}
