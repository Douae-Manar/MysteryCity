import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Toaster } from 'sonner';
import { AuthProvider } from './context/AuthContext';
import { Navbar } from './components/Navbar';
import { ProtectedRoute } from './components/ProtectedRoute';
import { HomePage } from './pages/HomePage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { DashboardPage } from './pages/DashboardPage';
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
import { AdminPage } from './pages/AdminPage';

export function App() {
    return (
        <BrowserRouter>
            <AuthProvider>
                <Toaster richColors position="top-right" />
                <Navbar />
                <Routes>
                    <Route path="/" element={<HomePage />} />
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/register" element={<RegisterPage />} />

                    <Route
                        path="/dashboard"
                        element={
                            <ProtectedRoute>
                                <DashboardPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/city"
                        element={
                            <ProtectedRoute>
                                <CityPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route
                        path="/solo/quiz"
                        element={
                            <ProtectedRoute>
                                <QuizPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/solo/memory"
                        element={
                            <ProtectedRoute>
                                <MemoryPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/solo/enigmes"
                        element={
                            <ProtectedRoute>
                                <LogicPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/solo/arena"
                        element={
                            <ProtectedRoute>
                                <ArenaPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route
                        path="/multi/:gameType"
                        element={
                            <ProtectedRoute>
                                <MultiplayerPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/join/:code"
                        element={
                            <ProtectedRoute>
                                <JoinRoomPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route
                        path="/leaderboard"
                        element={
                            <ProtectedRoute>
                                <LeaderboardPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/notifications"
                        element={
                            <ProtectedRoute>
                                <NotificationsPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/settings"
                        element={
                            <ProtectedRoute>
                                <SettingsPage />
                            </ProtectedRoute>
                        }
                    />
                    <Route
                        path="/admin"
                        element={
                            <ProtectedRoute>
                                <AdminPage />
                            </ProtectedRoute>
                        }
                    />

                    <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
            </AuthProvider>
        </BrowserRouter>
    );
}

export default App;