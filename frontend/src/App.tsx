import { Routes, Route } from 'react-router-dom'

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

function App() {
    return (
        <Routes>
            {/* Public pages */}
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />

            {/* Main application pages */}
            <Route element={<Layout />}>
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
    )
}

export default App