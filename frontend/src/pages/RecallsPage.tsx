import { useEffect, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { searchRecalls } from '../services/recallService'
import type { RecallFilters, RecallSummary } from '../types/recall'
import '../styles/recalls.css'

const PAGE_SIZE = 20
const EMPTY: RecallFilters = { q: '', manufacturer: '', productType: '', startDate: '', endDate: '' }
const fields: { key: keyof RecallFilters; label: string; placeholder?: string; type?: string }[] = [
    { key: 'q', label: 'Keyword', placeholder: 'Product, recall title or manufacturer' },
    { key: 'manufacturer', label: 'Manufacturer', placeholder: 'e.g. Samsung' },
    { key: 'productType', label: 'Product type (exact name)', placeholder: 'e.g. Refrigerators' },
    { key: 'startDate', label: 'Start date', type: 'date' },
    { key: 'endDate', label: 'End date', type: 'date' },
]

function readFilters(params: URLSearchParams): RecallFilters {
    return { q: params.get('q') || '', manufacturer: params.get('manufacturer') || '',
        productType: params.get('productType') || '', startDate: params.get('startDate') || '',
        endDate: params.get('endDate') || '' }
}

function RecallSearchForm({ initial, onSearch }: { initial: RecallFilters; onSearch: (filters: RecallFilters) => void }) {
    const [draft, setDraft] = useState(initial)
    const invalid = !!(draft.startDate && draft.endDate && draft.startDate > draft.endDate)
    function submit(event: FormEvent<HTMLFormElement>) {
        event.preventDefault()
        if (!invalid) onSearch(draft)
    }
    return <form className="recall-panel" onSubmit={submit}>
        <div className="recall-filter-grid">
            {fields.map(field => <label key={field.key} className={field.key === 'q' ? 'recall-wide' : ''}>
                {field.label}
                <input type={field.type || 'text'} value={draft[field.key]} placeholder={field.placeholder}
                    onChange={event => setDraft(previous => ({ ...previous, [field.key]: event.target.value }))} />
            </label>)}
        </div>
        {invalid && <p role="alert" className="recall-error">Start date must be on or before end date.</p>}
        <div className="recall-actions">
            <button type="button" onClick={() => { setDraft(EMPTY); onSearch(EMPTY) }}>Clear filters</button>
            <button className="recall-primary" type="submit" disabled={invalid}>Search recalls</button>
        </div>
    </form>
}

export default function RecallsPage() {
    const { apiFetch } = useAuth()
    const [params, setParams] = useSearchParams()
    const query = params.toString()
    // Keep search filters in the URL so browser Back restores the search.
    const filters = readFilters(params)
    const filterKey = JSON.stringify(filters)
    const [result, setResult] = useState<{ key: string; items: RecallSummary[]; error: string }>({ key: '', items: [], error: '' })
    const [retry, setRetry] = useState(0)
    const requestKey = `${filterKey}:${retry}`
    useEffect(() => {
        const controller = new AbortController()
        const activeFilters = JSON.parse(filterKey) as RecallFilters
        searchRecalls(apiFetch, activeFilters, controller.signal)
            .then(items => { if (!controller.signal.aborted) setResult({ key: requestKey, items, error: '' }) })
            .catch((error: unknown) => { if (!controller.signal.aborted) setResult({ key: requestKey, items: [], error: error instanceof Error ? error.message : 'Unable to load recalls.' }) })
        return () => controller.abort()
    }, [apiFetch, filterKey, requestKey])
    const loading = result.key !== requestKey
    const totalPages = Math.max(1, Math.ceil(result.items.length / PAGE_SIZE))
    const requestedPage = Number(params.get('page') || 1)
    const page = Number.isSafeInteger(requestedPage) ? Math.min(totalPages, Math.max(1, requestedPage)) : 1
    const visible = result.items.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)
    function applyFilters(next: RecallFilters) {
        const updated = new URLSearchParams()
        for (const [key, value] of Object.entries(next)) if (value.trim()) updated.set(key, value.trim())
        setParams(updated)
    }
    function changePage(next: number) {
        const updated = new URLSearchParams(params)
        updated.set('page', String(next))
        setParams(updated)
    }
    return <section className="recall-module">
        <header><h1>Search Recalls</h1><p className="recall-muted">Explore official U.S. Consumer Product Safety Commission recalls.</p></header>
        <RecallSearchForm key={filterKey} initial={filters} onSearch={applyFilters} />
        {loading ? <p role="status">Loading recalls…</p> : result.error ? <div className="recall-panel" role="alert">
            <p className="recall-error">{result.error}</p><button onClick={() => setRetry(value => value + 1)}>Try again</button>
            <Link to="/login"> Sign in</Link>
        </div> : <>
            <div className="recall-result-heading"><h2>Recall results</h2><p role="status">{result.items.length.toLocaleString()} recalls found</p></div>
            {visible.length === 0 ? <div className="recall-panel">No recalls match your filters. Try a different keyword or clear filters.</div> : <>
                <div className="recall-results">{visible.map(recall => <article className="recall-panel" key={recall.recallId}>
                    <p className="recall-muted">{recall.recallDate || 'Date not specified'} · Recall #{recall.recallNumber || 'Not specified'}</p>
                    <h3>{recall.title}</h3>
                    <Link to={`/recalls/${recall.recallId}`} state={{ recallSearch: query }}>View details <span aria-hidden="true">→</span></Link>
                </article>)}</div>
                <nav className="recall-pagination" aria-label="Recall result pages">
                    <button disabled={page === 1} onClick={() => changePage(page - 1)}>Previous</button>
                    <span>Page {page} of {totalPages}</span>
                    <button disabled={page === totalPages} onClick={() => changePage(page + 1)}>Next</button>
                </nav>
            </>}
        </>}
    </section>
}
