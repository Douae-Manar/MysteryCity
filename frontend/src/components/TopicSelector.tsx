import { useState } from 'react';
import { Sparkles, Search } from 'lucide-react';

export interface TopicSelection {
    domain: string;
    subtopic: string;
}

const DOMAINS: Record<string, string[]> = {
    Programmation: ['Python', 'Java', 'JavaScript / TypeScript', 'C / C++', 'SQL', 'HTML / CSS'],
    Langues: ['Anglais', 'Espagnol', 'Français', 'Allemand', 'Arabe'],
    'Culture générale': ['Histoire', 'Géographie', 'Arts', 'Cinéma', 'Sport'],
    Sciences: ['Physique', 'Biologie', 'Chimie', 'Mathématiques', 'Astronomie'],
    Géographie: ['Pays', 'Drapeaux', 'Capitales', 'Cartes et reliefs'],
};

interface TopicSelectorProps {
    value: TopicSelection;
    onChange: (next: TopicSelection) => void;
    onGenerate: (next: TopicSelection) => void;
    loading?: boolean;
}

export function TopicSelector({ value, onChange, onGenerate, loading = false }: TopicSelectorProps) {
    const [query, setQuery] = useState(value.domain || 'Programmation');
    const domainKeys = Object.keys(DOMAINS);
    const subtopics = DOMAINS[value.domain] || [];

    const handleDomainClick = (domain: string) => {
        const firstSub = DOMAINS[domain]?.[0] || '';
        const next = { domain, subtopic: firstSub };
        setQuery(domain);
        onChange(next);
    };

    const handleQueryChange = (val: string) => {
        setQuery(val);
        const found = domainKeys.find((d) => d.toLowerCase() === val.trim().toLowerCase());
        if (found) {
            onChange({ domain: found, subtopic: DOMAINS[found][0] || '' });
        } else {
            onChange({ domain: val, subtopic: '' });
        }
    };

    return (
        <div className="mc-card" style={{ padding: '1.5rem', marginBottom: '1.25rem', background: 'rgba(9, 14, 30, 0.92)' }}>
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, color: '#f5c542', fontSize: '0.8rem', fontWeight: 700, marginBottom: 6 }}>
                <Sparkles size={14} /> APPRENTISSAGE LIBRE · NIVEAU 1
            </div>
            <h2 style={{ margin: '0 0 0.35rem', fontSize: '1.35rem' }}>Quel domaine voulez-vous explorer ?</h2>
            <p style={{ margin: '0 0 1rem', color: '#94a3b8', fontSize: '0.9rem' }}>
                Saisissez n&apos;importe quel sujet pour afficher les options et générer un quiz adapté.
            </p>

            <div style={{ position: 'relative', marginBottom: '0.9rem' }}>
                <Search size={16} color="#94a3b8" style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }} />
                <input
                    className="mc-input"
                    style={{ paddingLeft: 36 }}
                    value={query}
                    onChange={(e) => handleQueryChange(e.target.value)}
                    placeholder="Programmation"
                />
            </div>

            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: '1rem' }}>
                {domainKeys.map((domain) => {
                    const active = value.domain === domain;
                    return (
                        <button
                            key={domain}
                            type="button"
                            onClick={() => handleDomainClick(domain)}
                            className={active ? 'mc-btn' : 'mc-btn-secondary'}
                            style={{ padding: '0.45rem 0.9rem', fontSize: '0.88rem' }}
                        >
                            {domain}
                        </button>
                    );
                })}
            </div>

            {subtopics.length > 0 && (
                <div style={{ marginBottom: '1.15rem' }}>
                    <div style={{ color: '#cbd5e1', fontSize: '0.86rem', marginBottom: 8 }}>
                        Choisissez une spécialité ({value.domain.toLowerCase()}) :
                    </div>
                    <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                        {subtopics.map((sub) => {
                            const active = value.subtopic === sub;
                            return (
                                <button
                                    key={sub}
                                    type="button"
                                    onClick={() => onChange({ ...value, subtopic: sub })}
                                    className={active ? 'mc-btn' : 'mc-btn-secondary'}
                                    style={{ padding: '0.4rem 0.85rem', fontSize: '0.86rem' }}
                                >
                                    {sub}
                                </button>
                            );
                        })}
                    </div>
                </div>
            )}

            <button
                type="button"
                className="mc-btn"
                disabled={loading || !value.domain.trim()}
                onClick={() => onGenerate({ domain: value.domain.trim(), subtopic: value.subtopic.trim() })}
            >
                {loading ? 'Génération...' : 'Générer le quiz'}
            </button>
        </div>
    );
}