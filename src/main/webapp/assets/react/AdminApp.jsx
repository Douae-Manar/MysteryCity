const { useState, useEffect } = React;

function AdminApp() {
    const [stats, setStats] = useState(null);
    const [feedbacks, setFeedbacks] = useState([]);
    const [loading, setLoading] = useState(true);
    const [activeTab, setActiveTab] = useState('stats');

    useEffect(() => {
        fetchStats();
        fetchFeedbacks();
    }, []);

    const fetchStats = async () => {
        try {
            const res = await fetch('/mysterycity/api/admin/stats');
            const data = await res.json();
            setStats(data);
        } catch (error) {
            console.error('Error fetching stats:', error);
        }
    };

    const fetchFeedbacks = async () => {
        try {
            const res = await fetch('/mysterycity/api/admin/feedbacks');
            const data = await res.json();
            setFeedbacks(data);
            setLoading(false);
        } catch (error) {
            console.error('Error fetching feedbacks:', error);
            setLoading(false);
        }
    };

    const deleteFeedback = async (id) => {
        if (!confirm('Supprimer ce feedback ?')) return;
        try {
            await fetch(`/mysterycity/api/admin/feedbacks/${id}`, { method: 'DELETE' });
            setFeedbacks(feedbacks.filter(f => f.id !== id));
        } catch (error) {
            console.error('Error deleting feedback:', error);
        }
    };

    if (loading) return <div className="admin-loading">Chargement...</div>;

    return (
        <div className="admin-container">
            <header className="admin-header">
                <h1>🔐 Espace Administrateur</h1>
                <nav className="admin-nav">
                    <button className={activeTab === 'stats' ? 'active' : ''} onClick={() => setActiveTab('stats')}>
                        📊 Statistiques
                    </button>
                    <button className={activeTab === 'feedbacks' ? 'active' : ''} onClick={() => setActiveTab('feedbacks')}>
                        💬 Avis
                    </button>
                    <button className={activeTab === 'notifications' ? 'active' : ''} onClick={() => setActiveTab('notifications')}>
                        🔔 Notifications
                    </button>
                </nav>
            </header>

            <main className="admin-content">
                {activeTab === 'stats' && (
                    <div className="stats-section">
                        <h2>Statistiques Générales</h2>
                        <div className="stats-grid">
                            <div className="stat-card">
                                <h3>Utilisateurs</h3>
                                <p className="stat-value">{stats?.totalUsers || 0}</p>
                            </div>
                            <div className="stat-card">
                                <h3>Utilisateurs Actifs</h3>
                                <p className="stat-value">{stats?.activeUsers || 0}</p>
                            </div>
                            <div className="stat-card">
                                <h3>Avis Totaux</h3>
                                <p className="stat-value">{stats?.totalFeedbacks || 0}</p>
                            </div>
                            <div className="stat-card">
                                <h3>Note Moyenne</h3>
                                <p className="stat-value">{stats?.averageRating?.toFixed(1) || '0.0'}/5</p>
                            </div>
                        </div>
                    </div>
                )}

                {activeTab === 'feedbacks' && (
                    <div className="feedbacks-section">
                        <h2>Avis des Joueurs</h2>
                        <div className="feedbacks-list">
                            {feedbacks.length === 0 ? (
                                <p>Aucun avis pour le moment.</p>
                            ) : (
                                feedbacks.map(feedback => (
                                    <div key={feedback.id} className="feedback-card">
                                        <div className="feedback-header">
                                            <span className="feedback-name">{feedback.visitorName || 'Anonyme'}</span>
                                            <span className="feedback-date">{new Date(feedback.createdAt).toLocaleDateString('fr-FR')}</span>
                                        </div>
                                        <div className="feedback-rating">
                                            {'★'.repeat(feedback.rating || 0)}{'☆'.repeat(5 - (feedback.rating || 0))}
                                        </div>
                                        <p className="feedback-message">{feedback.message}</p>
                                        <div className="feedback-category">
                                            <span className="category-badge">{feedback.category}</span>
                                        </div>
                                        <button className="delete-btn" onClick={() => deleteFeedback(feedback.id)}>
                                            🗑️ Supprimer
                                        </button>
                                    </div>
                                ))
                            )}
                        </div>
                    </div>
                )}

                {activeTab === 'notifications' && (
                    <div className="notifications-section">
                        <h2>Envoyer une Notification Globale</h2>
                        <form className="notification-form">
                            <div className="form-group">
                                <label>Type</label>
                                <select>
                                    <option value="INFO">ℹ️ Information</option>
                                    <option value="SUCCESS">✅ Succès</option>
                                    <option value="WARNING">⚠️ Avertissement</option>
                                    <option value="ERROR">❌ Erreur</option>
                                </select>
                            </div>
                            <div className="form-group">
                                <label>Titre</label>
                                <input type="text" placeholder="Titre de la notification" />
                            </div>
                            <div className="form-group">
                                <label>Message</label>
                                <textarea placeholder="Message de la notification" rows="4"></textarea>
                            </div>
                            <button type="submit" className="submit-btn">Envoyer à tous</button>
                        </form>
                    </div>
                )}
            </main>
        </div>
    );
}

ReactDOM.createRoot(document.getElementById('admin-root')).render(<AdminApp />);
