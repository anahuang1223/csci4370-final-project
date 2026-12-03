import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getAnalytics } from '../services/analyticsService'
import type { Analytics } from '../types/analytics'
import { useAuth } from '../context/AuthContext'
import '../styles/analytics.css'

function AnalyticsPage() {
    const { apiFetch } = useAuth()
    const navigate = useNavigate()
    const [analytics, setAnalytics] = useState<Analytics | null>(null)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [refresh, setRefresh] = useState(0)

    // Retrieves analytics when the page loads or the user retries.
    useEffect(() => {
        let active = true

        async function loadAnalytics() {
            setLoading(true)
            setError('')

            try {
                const data = await getAnalytics(apiFetch)
                if (active) setAnalytics(data)
            } catch (err) {
                if (active) {
                    setAnalytics(null)
                    setError(err instanceof Error ? err.message : 'Unable to load analytics.')
                }
            } finally {
                if (active) setLoading(false)
            }
        }

        void loadAnalytics()

        return () => {
            active = false
        }
    }, [apiFetch, refresh])

    // Uses the largest brand count to determine the width of each bar.
    const maxBrandCount = Math.max(1, ...(analytics?.productsByBrand.map(group => group.count) ?? []))

    return (
        <div className="analytics-page">
            <header className="analytics-heading">
                <h1>Analytics</h1>
                <p>Explore inventory and recall statistics.</p>
            </header>

            {loading && <p role="status">Loading analytics...</p>}

            {!loading && error && (
                <div className="analytics-error" role="alert">
                    {error}
                    {error === 'Please log in to access your analytics.' ? (
                        <button onClick={() => navigate('/login')}>Log In</button>
                    ) : (
                        <button onClick={() => setRefresh(value => value + 1)}>Retry</button>
                    )}
                </div>
            )}

            {!loading && !error && analytics && (
                <>
                    <div className="analytics-stat-grid">
                        <section className="analytics-stat-card">
                            <h2>Total Products</h2>
                            <p className="analytics-stat-value">{analytics.totalProducts}</p>
                            <p className="analytics-stat-description">Products in your inventory</p>
                        </section>
                        <section className="analytics-stat-card">
                            <h2>Matched Products</h2>
                            <p className="analytics-stat-value analytics-warning">{analytics.matchedProducts}</p>
                            <p className="analytics-stat-description">Products with saved recall matches</p>
                        </section>
                        <section className="analytics-stat-card">
                            <h2>Total Recall Matches</h2>
                            <p className="analytics-stat-value">{analytics.totalMatches}</p>
                            <p className="analytics-stat-description">Saved matches across all statuses</p>
                        </section>
                        <section className="analytics-stat-card">
                            <h2>New Alerts</h2>
                            <p className="analytics-stat-value analytics-danger">{analytics.newAlerts}</p>
                            <p className="analytics-stat-description">Recall matches with new status</p>
                        </section>
                    </div>

                    {analytics.totalProducts === 0 && (
                        <div className="analytics-empty">
                            <p>Your inventory is empty. Add products to see your statistics.</p>
                            <button onClick={() => navigate('/inventory')}>Go to My Inventory</button>
                        </div>
                    )}

                    <section className="analytics-brand-panel">
                        <h2>Products by Brand</h2>
                        {analytics.productsByBrand.length === 0 ? (
                            <p className="analytics-stat-description">No brand statistics available.</p>
                        ) : (
                            <ul className="analytics-brand-list">
                                {analytics.productsByBrand.map((group, index) => (
                                    <li className="analytics-brand-row" key={`${group.brand}-${index}`}>
                                        <span className="analytics-brand-name">{group.brand}</span>
                                        <div className="analytics-bar-track" aria-hidden="true">
                                            <div className="analytics-bar" style={{ width: `${group.count / maxBrandCount * 100}%` }} />
                                        </div>
                                        <span className="analytics-brand-count">{group.count}</span>
                                    </li>
                                ))}
                            </ul>
                        )}
                    </section>
                    <p className="analytics-note">Recall matches are potential matches, not confirmed recalls. No matches does not guarantee product safety.</p>
                </>
            )}
        </div>
    )
}

export default AnalyticsPage