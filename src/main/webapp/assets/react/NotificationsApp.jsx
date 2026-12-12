// NotificationsApp.jsx — Composant React pour les notifications système
// Monté sur #notifications-container dans notifications.jsp
const { useState: useStateN, useEffect: useEffectN } = React;

function NotificationsApp() {
    const [notifications, setNotifications] = useStateN([]);
    const [loading, setLoading] = useStateN(true);
    const [error, setError] = useStateN(null);

    useEffectN(() => {
        fetch('/mysterycity/api/notifications')
            .then(r => {
                if (!r.ok) throw new Error('Erreur serveur');
                return r.json();
            })
            .then(data => { setNotifications(data); setLoading(false); })
            .catch(() => { setError('Erreur de connexion'); setLoading(false); });
    }, []);

    const typeLabel = { INFO: 'Info', SUCCESS: 'Succès', WARNING: 'Attention', ERROR: 'Erreur' };

    return (
        <div className="notifications-wrapper">
            <div className="notifications-header">
                <h1>
                    <span className="inline-ico">
                        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                            <path d="M18 8A6 6 0 0 0 6 2c0 7-3 9-12 9"/>
                            <path d="M13.73 21a2 2 0 0 1-3.46 0"/>
                            <path d="M12 2v2"/><path d="M12 22v-2"/>
                            <path d="M4.93 4.93l1.41 1.41"/><path d="M17.66 17.66l1.41 1.41"/>
                            <path d="M2 12h2"/><path d="M22 12h-2"/>
                            <path d="M6.34 17.66l-1.41 1.41"/><path d="M19.07 4.93l-1.41 1.41"/>
                        </svg>
                    </span>
                    Notifications
                </h1>
                <p>Informations importantes sur Mystery City</p>
            </div>

            {loading && <div className="loading-state"><p>Chargement des notifications...</p></div>}
            {error && <div className="alert alert-error">{error}</div>}
            {!loading && !error && notifications.length === 0 && (
                <div className="empty-state"><p>Aucune notification active pour le moment.</p></div>
            )}

            {!loading && !error && notifications.length > 0 && (
                <div className="notifications-list">
                    {notifications.map(n => (
                        <div key={n.id} className={`notification-card notif-${(n.type || 'info').toLowerCase()}`}>
                            <div className="notif-header">
                                <span className="notif-type">{typeLabel[n.type] || n.type}</span>
                                <span className="notif-date">
                                    {n.createdAt ? new Date(n.createdAt).toLocaleDateString('fr-FR') : ''}
                                </span>
                            </div>
                            <h3 className="notif-title">{n.title}</h3>
                            <p className="notif-message">{n.message}</p>
                        </div>
                    ))}
                </div>
            )}
        </div>
    );
}

const rootN = ReactDOM.createRoot(document.getElementById('notifications-container'));
rootN.render(<NotificationsApp />);
