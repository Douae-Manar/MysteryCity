import type { ReactNode } from 'react';
import { BrowserRouter, Navigate, Route, Routes, useParams } from 'react-router-dom';
import { Toaster } from 'sonner';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import { LoginPage } from './pages/LoginPage';
import { CityPage } from './pages/CityPage';
import { QuizPage } from './pages/QuizPage';
import { MemoryPage } from './pages/MemoryPage';
import { LogicPage } from './pages/LogicPage';
import { ArenaPage } from './pages/ArenaPage';
import { MultiplayerPage } from './pages/MultiplayerPage';
import { JoinRoomPage } from './pages/JoinRoomPage';
import { LeaderboardPage } from './pages/LeaderboardPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { SettingsPage } from './pages/SettingsPage';
import { RegisterPage } from './pages/RegisterPage';
import { AdminPage } from './pages/AdminPage';

function PrivateRoute({ children }: { children: ReactNode }) {
    const { user, loading } = useAuth();
    if (loading) return null;
    if (!user) return <Navigate to="/login" replace />;
    return <>{children}</>;
}

function PublicOnlyRoute({ children }: { children: ReactNode }) {
    const { user, loading } = useAuth();
    if (loading) return null;
    if (user) return <Navigate to="/city" replace />;
    return <>{children}</>;
}

// /multi/:gameType partage le même composant entre Traître et Escape Room :
// sans key, React réutilise l'instance et tout le state (salon, chat, WS)
// fuiterait d'un jeu vers l'autre. La key force un remount par jeu.
function MultiplayerRoute() {
    const { gameType = 'ESCAPE_ROOM' } = useParams();
    return <MultiplayerPage key={gameType.toUpperCase()} />;
}

function AppRoutes() {
    const { user } = useAuth();

    return (
        <>
            <Navbar />
            <Routes>
                <Route path="/" element={<Navigate to={user ? '/city' : '/login'} replace />} />
                <Route path="/login" element={<PublicOnlyRoute><LoginPage /></PublicOnlyRoute>} />
                <Route path="/register" element={<PublicOnlyRoute><RegisterPage /></PublicOnlyRoute>} />
                <Route path="/city" element={<PrivateRoute><CityPage /></PrivateRoute>} />
                <Route path="/solo/quiz" element={<PrivateRoute><QuizPage /></PrivateRoute>} />
                <Route path="/solo/memory" element={<PrivateRoute><MemoryPage /></PrivateRoute>} />
                <Route path="/solo/enigmes" element={<PrivateRoute><LogicPage /></PrivateRoute>} />
                <Route path="/solo/arena" element={<PrivateRoute><ArenaPage /></PrivateRoute>} />
                <Route path="/multi/:gameType" element={<PrivateRoute><MultiplayerRoute /></PrivateRoute>} />
                <Route path="/join" element={<PrivateRoute><JoinRoomPage /></PrivateRoute>} />
                <Route path="/join/:code" element={<PrivateRoute><JoinRoomPage /></PrivateRoute>} />
                <Route path="/leaderboard" element={<LeaderboardPage />} />
                <Route path="/notifications" element={<PrivateRoute><NotificationsPage /></PrivateRoute>} />
                <Route path="/settings" element={<PrivateRoute><SettingsPage /></PrivateRoute>} />
                <Route path="/admin" element={<PrivateRoute><AdminPage /></PrivateRoute>} />
                <Route path="*" element={<Navigate to={user ? '/city' : '/login'} replace />} />
            </Routes>
        </>
    );
}

export function App() {
    return (
        <AuthProvider>
            <BrowserRouter>
                <Toaster richColors position="top-right" />
                <AppRoutes />
            </BrowserRouter>
        </AuthProvider>
    );
}

export default App;