import { Link } from 'react-router-dom'
import { useEffect, useState } from 'react'
import type { MatchStatus, MultipleNoticeProduct, RecallMatch } from '../types/match'
import { checkForRecalls, getMatches, getMultipleNoticeProducts, updateMatchStatus } from '../services/matchService'
import { useAuth } from '../context/AuthContext'
import '../styles/alerts.css'

type View = 'NEW' | 'HISTORY'
type HistoryFilter = 'ALL' | 'VIEWED' | 'DISMISSED'

const statusLabels: Record<MatchStatus, string> = {
    NEW: 'New',
    VIEWED: 'Viewed',
    DISMISSED: 'Dismissed'
}

function errorMessage(error: unknown): string {
    return error instanceof Error ? error.message : 'An unexpected error occurred.'
}

/**
 * Only allows official links that use http or https.
 */
function safeUrl(value: string | null): string | null {
    if (!value) return null
    try {
        const url = new URL(value)
        return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : null
    } catch {
        return null
    }
}

function productDetails(match: RecallMatch): string {
    const details = [
        match.brand,
        match.modelNumber ? `Model ${match.modelNumber}` : null,
        match.upc ? `UPC ${match.upc}` : null
    ].filter(Boolean)
    return details.length > 0 ? details.join(' · ') : 'No brand, model or UPC entered'
}

function AlertsPage() {
    const { apiFetch } = useAuth()
    const [matches, setMatches] = useState<RecallMatch[]>([])
    const [multipleNotices, setMultipleNotices] = useState<MultipleNoticeProduct[]>([])
    const [view, setView] = useState<View>('NEW')
    const [historyFilter, setHistoryFilter] = useState<HistoryFilter>('ALL')
    const [productFilter, setProductFilter] = useState<number | null>(null)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [actionError, setActionError] = useState('')
    const [message, setMessage] = useState('')
    const [checking, setChecking] = useState(false)
    const [updatingId, setUpdatingId] = useState<number | null>(null)
    const [refresh, setRefresh] = useState(0)

    // Loads all matches and the multiple-notice summary whenever the refresh counter changes.
    useEffect(() => {
        let active = true
        async function loadAlerts() {
            setLoading(true)
            setError('')
            try {
                const [allMatches, multiple] = await Promise.all([
                    getMatches(apiFetch),
                    getMultipleNoticeProducts(apiFetch)
                ])
                if (!active) return
                setMatches(allMatches)
                setMultipleNotices(multiple)
            } catch (error) {
                if (active) setError(errorMessage(error))
            } finally {
                if (active) setLoading(false)
            }
        }
        void loadAlerts()
        return () => { active = false }
    }, [apiFetch, refresh])

    async function runCheck() {
        if (checking) return
        setChecking(true)
        setActionError('')
        setMessage('')
        try {
            const summary = await checkForRecalls(apiFetch)
            if (summary.checkedProducts === 0) {
                setMessage('Your inventory is empty. Add products in My Inventory, then check again.')
            } else {
                const products = `${summary.checkedProducts} ${summary.checkedProducts === 1 ? 'product' : 'products'}`
                const found = `${summary.newMatches} new potential ${summary.newMatches === 1 ? 'match' : 'matches'}`
                setMessage(`Checked ${products}: ${found}, ${summary.totalMatches} in total.`)
            }
            setView('NEW')
            setRefresh(value => value + 1)
        } catch (error) {
            setActionError(errorMessage(error))
        } finally {
            setChecking(false)
        }
    }

    async function changeStatus(match: RecallMatch, status: MatchStatus) {
        if (updatingId !== null) return
        setUpdatingId(match.matchId)
        setActionError('')
        setMessage('')
        try {
            const updated = await updateMatchStatus(apiFetch, match.matchId, status)
            setMatches(previous => previous.map(item => item.matchId === updated.matchId ? updated : item))
            setMultipleNotices(previous => previous.map(product => product.userProductId === match.userProductId && match.status === 'NEW'
                ? { ...product, newCount: Math.max(0, product.newCount - 1) }
                : product))
            setMessage(status === 'DISMISSED' ? 'Alert dismissed. You can find it under History.' : 'Alert marked as viewed. You can find it under History.')
        } catch (error) {
            setActionError(errorMessage(error))
        } finally {
            setUpdatingId(null)
        }
    }

    // Tab counts and the list both respect the optional product filter
    const scoped = productFilter === null ? matches : matches.filter(match => match.userProductId === productFilter)
    const newCount = scoped.filter(match => match.status === 'NEW').length
    const historyCount = scoped.length - newCount
    const filteredProduct = multipleNotices.find(product => product.userProductId === productFilter)
    const visible = scoped.filter(match => view === 'NEW'
        ? match.status === 'NEW'
        : match.status !== 'NEW' && (historyFilter === 'ALL' || match.status === historyFilter))

    return (
        <section className="alerts-page">
            <header className="alerts-heading">
                <div>
                    <h1>Recall Alerts</h1>
                    <p>Potential recall matches for the products in your inventory.</p>
                </div>
                <button className="alerts-primary" onClick={() => void runCheck()} disabled={checking || loading}>
                    {checking ? 'Checking...' : 'Check for Recalls'}
                </button>
            </header>

            <p className="alerts-notice">
                These are <strong>potential matches</strong> based on the product details you entered, not confirmation
                that your product is recalled. Compare the details with the official recall notice. A product with no
                match is not guaranteed to be safe.
            </p>

            {message && <p className="alerts-success" role="status">{message}</p>}
            {actionError && <p className="alerts-error" role="alert">{actionError}</p>}

            {multipleNotices.length > 0 && (
                <div className="alerts-panel">
                    <h2>Products with more than one recall notice</h2>
                    <ul className="alerts-multiple">
                        {multipleNotices.map(product => (
                            <li key={product.userProductId}>
                                <span>
                                    <strong>{product.productName}</strong>{product.brand ? ` (${product.brand})` : ''}
                                    {' — '}{product.noticeCount} notices{product.newCount > 0 ? `, ${product.newCount} new` : ''}
                                    {product.latestRecallDate ? `, most recent ${product.latestRecallDate}` : ''}
                                </span>
                                <button onClick={() => setProductFilter(product.userProductId)} disabled={productFilter === product.userProductId}>
                                    Show alerts
                                </button>
                            </li>
                        ))}
                    </ul>
                </div>
            )}

            <div className="alerts-panel">
                <div className="alerts-toolbar">
                    <div className="alerts-tabs" role="group" aria-label="Alert view">
                        <button className={view === 'NEW' ? 'active' : ''} aria-pressed={view === 'NEW'} onClick={() => setView('NEW')}>
                            New ({newCount})
                        </button>
                        <button className={view === 'HISTORY' ? 'active' : ''} aria-pressed={view === 'HISTORY'} onClick={() => setView('HISTORY')}>
                            History ({historyCount})
                        </button>
                    </div>
                    {view === 'HISTORY' && (
                        <div className="alerts-tabs alerts-subfilter" role="group" aria-label="History status filter">
                            {(['ALL', 'VIEWED', 'DISMISSED'] as const).map(value => (
                                <button key={value} className={historyFilter === value ? 'active' : ''} aria-pressed={historyFilter === value} onClick={() => setHistoryFilter(value)}>
                                    {value === 'ALL' ? 'All' : statusLabels[value]} ({value === 'ALL' ? historyCount : scoped.filter(match => match.status === value).length})
                                </button>
                            ))}
                        </div>
                    )}
                    {productFilter !== null && (
                        <p className="alerts-filter">
                            Showing alerts for {filteredProduct?.productName ?? 'one product'}
                            <button onClick={() => setProductFilter(null)}>Show all products</button>
                        </p>
                    )}
                </div>

                {loading ? <p role="status">Loading alerts...</p> : error ? (
                    <div role="alert" className="alerts-error">
                        {error}
                        <button onClick={() => setRefresh(value => value + 1)}>Retry</button>
                    </div>
                ) : visible.length === 0 ? (
                    <p className="alerts-empty">
                        {view === 'NEW'
                            ? matches.length === 0
                                ? 'No alerts yet. Use Check for Recalls to compare your inventory with official CPSC recalls.'
                                : 'No new alerts. Viewed and dismissed alerts are under History.'
                            : 'No viewed or dismissed alerts yet.'}
                    </p>
                ) : (
                    <ul className="alerts-list">
                        {visible.map(match => {
                            const officialUrl = safeUrl(match.officialUrl)
                            const busy = updatingId === match.matchId
                            return (
                                <li key={match.matchId} className={`alerts-card status-${match.status.toLowerCase()}`}>
                                    <div className="alerts-card-top">
                                        <span className={`alerts-badge badge-${match.status.toLowerCase()}`}>{statusLabels[match.status]}</span>
                                        <span className="alerts-muted">Potential match · Recall date {match.recallDate ?? 'unknown'}</span>
                                    </div>

                                    <h3>{match.productName}</h3>
                                    <p className="alerts-muted">{productDetails(match)}</p>

                                    <dl className="alerts-details">
                                        <dt>Recall</dt>
                                        <dd><Link to={`/recalls/${match.recallId}`}>{match.recallTitle}</Link></dd>
                                        <dt>Why it matched</dt>
                                        <dd>{match.matchReason}</dd>
                                        <dt>Hazard</dt>
                                        <dd>{match.hazards.length > 0 ? match.hazards.join(' ') : 'Not listed in the recall data.'}</dd>
                                        <dt>Remedy</dt>
                                        <dd>{match.remedies.length > 0 ? match.remedies.join(', ') : 'Not listed in the recall data.'}</dd>
                                    </dl>

                                    <div className="alerts-actions">
                                        <Link to={`/recalls/${match.recallId}`}>View recall details</Link>
                                        {officialUrl && <a href={officialUrl} target="_blank" rel="noopener noreferrer">Official notice ↗</a>}
                                        <span className="alerts-spacer" />
                                        {match.status === 'NEW' && (
                                            <button disabled={busy} onClick={() => void changeStatus(match, 'VIEWED')}>Mark as viewed</button>
                                        )}
                                        {match.status !== 'DISMISSED' && (
                                            <button className="alerts-dismiss" disabled={busy} onClick={() => void changeStatus(match, 'DISMISSED')}>Dismiss</button>
                                        )}
                                    </div>
                                </li>
                            )
                        })}
                    </ul>
                )}
            </div>
        </section>
    )
}

export default AlertsPage
