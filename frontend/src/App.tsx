import { Routes, Route, Navigate } from 'react-router-dom'
import type { ReactNode } from 'react'

import { AuthProvider, useAuth } from './context/AuthContext'
import Layout from './components/Layout'

import DashboardPage from './pages/DashboardPage'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import ProfilePage from './pages/ProfilePage'
import InventoryPage from './pages/InventoryPage'
import AnalyticsPage from './pages/AnalyticsPage'
import RecallsPage from './pages/RecallsPage'
import RecallDetailsPage from './pages/RecallDetailsPage'
import ReceiptScannerPage from './pages/ReceiptScannerPage'
import ReceiptsPage from './pages/ReceiptsPage'
import AlertsPage from './pages/AlertsPage'

import './App.css'

function ProtectedRoute({ children }: { children: ReactNode }) {
    const { user, loading } = useAuth()

    if (loading) {
        return <p style={{ padding: '2rem' }}>Loading session...</p>
    }

    if (!user) {
        return <Navigate to="/login" replace />
    }

    return <>{children}</>
}

function PublicOnlyRoute({ children }: { children: ReactNode }) {
    const { user, loading } = useAuth()

    if (loading) {
        return <p style={{ padding: '2rem' }}>Loading...</p>
    }

    if (user) {
        return <Navigate to="/" replace />
    }

    return <>{children}</>
}

function App() {
    return (
        <AuthProvider>
            <Routes>
                {/* Public pages */}
                <Route
                    path="/login"
                    element={
                        <PublicOnlyRoute>
                            <LoginPage />
                        </PublicOnlyRoute>
                    }
                />
                <Route
                    path="/register"
                    element={
                        <PublicOnlyRoute>
                            <RegisterPage />
                        </PublicOnlyRoute>
                    }
                />

                {/* Protected main application pages */}
                <Route
                    element={
                        <ProtectedRoute>
                            <Layout />
                        </ProtectedRoute>
                    }
                >
                    <Route index element={<DashboardPage />} />
                    <Route path="inventory" element={<InventoryPage />} />
                    <Route path="analytics" element={<AnalyticsPage />} />
                    <Route path="recalls" element={<RecallsPage />} />
                    <Route path="recalls/:id" element={<RecallDetailsPage />} />
                    <Route path="receipts/scan" element={<ReceiptScannerPage />} />
                    <Route path="receipts" element={<ReceiptsPage />} />
                    <Route path="alerts" element={<AlertsPage />} />
                    <Route path="profile" element={<ProfilePage />} />

                    <Route path="*" element={<h1>Page Not Found</h1>} />
                </Route>
            </Routes>
        </AuthProvider>
    )
}

export default App
