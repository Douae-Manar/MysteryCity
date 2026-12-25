import { useEffect, useState } from 'react';
import { apiFetch } from '../api/client';
import { useAuth } from '../context/AuthContext';

export interface CityLocationItem {
    name?: string;
    location?: string;
    gameType?: string;
    title?: string;
    unlocked?: boolean;
    completed?: boolean;
    status?: string;
}

export type ZoneStatus = 'LOADING' | 'AVAILABLE' | 'LOCKED' | 'COMPLETED';

export interface CityLevels {
    level2Unlocked?: boolean;
    level3Unlocked?: boolean;
}

const ALIASES: Record<string, string[]> = {
    QUIZ: ['QUIZ', 'BIBLIOTHEQUE', 'LIBRARY'],
    MEMORY: ['MEMORY', 'FORET', 'FOREST'],
    LOGIC: ['LOGIC', 'ENIGME', 'LABORATOIRE', 'LAB'],
    ARENA: ['ARENA', 'ARENE'],
    TRAITOR: ['TRAITOR', 'TRAITRE'],
    ESCAPE_ROOM: ['ESCAPE_ROOM', 'ESCAPE'],
};

function normalize(s: string): string {
    return s
        .toUpperCase()
        .normalize('NFD')
        .replace(/[̀-ͯ]/g, '');
}

/**
 * État de déblocage d'une zone de la ville (mêmes règles que CityPage) :
 * interroge GET /api/city une fois et matche la zone par gameType/location/nom.
 */
export function useCityStatus(zoneKey: string): { status: ZoneStatus; items: CityLocationItem[]; levels: CityLevels; loaded: boolean } {
    const { isGuest } = useAuth();
    const [items, setItems] = useState<CityLocationItem[]>([]);
    const [levels, setLevels] = useState<CityLevels>({});
    const [loaded, setLoaded] = useState(false);

    useEffect(() => {
        if (isGuest) {
            setItems([]);
            setLevels({});
            setLoaded(true);
            return;
        }
        let cancelled = false;
        apiFetch<unknown>('/city')
            .then((res) => {
                if (cancelled) return;
                const list: CityLocationItem[] = [];
                const lv: CityLevels = {};
                if (Array.isArray(res)) {
                    list.push(...(res as CityLocationItem[]));
                } else if (res && typeof res === 'object') {
                    const root = res as { levels?: Record<string, unknown> };
                    if (root.levels) {
                        Object.entries(root.levels).forEach(([key, lvl]) => {
                            const levelObj = lvl as { unlocked?: boolean; locations?: CityLocationItem[] } | CityLocationItem[];
                            if (key === 'level2') lv.level2Unlocked = Boolean((levelObj as { unlocked?: boolean })?.unlocked);
                            if (key === 'level3') lv.level3Unlocked = Boolean((levelObj as { unlocked?: boolean })?.unlocked);
                            const locs = levelObj as { locations?: CityLocationItem[] } | CityLocationItem[];
                            if (Array.isArray(locs)) list.push(...locs);
                            else if (Array.isArray((locs as { locations?: CityLocationItem[] }).locations)) {
                                list.push(...(locs as { locations: CityLocationItem[] }).locations);
                            }
                        });
                    }
                }
                setItems(list);
                setLevels(lv);
            })
            .catch(() => {})
            .finally(() => {
                if (!cancelled) setLoaded(true);
            });
        return () => {
            cancelled = true;
        };
    }, [isGuest]);

    if (isGuest) return { status: 'AVAILABLE', items, levels, loaded: true };
    if (!loaded) return { status: 'LOADING', items, levels, loaded: false };

    const tokens = ALIASES[zoneKey] ?? [zoneKey];
    const match = items.find((item) => {
        const hay = normalize(`${item.gameType || ''} ${item.location || ''} ${item.name || ''} ${item.title || ''}`);
        return tokens.some((t) => hay.includes(normalize(t)));
    });

    if (match) {
        if (match.status === 'COMPLETED' || match.completed) return { status: 'COMPLETED', items, levels, loaded: true };
        if (match.status === 'LOCKED' || match.unlocked === false) return { status: 'LOCKED', items, levels, loaded: true };
        return { status: 'AVAILABLE', items, levels, loaded: true };
    }

    // Données indisponibles : on laisse le backend trancher (évite de bloquer à tort)
    return { status: 'AVAILABLE', items, levels, loaded: true };
}
