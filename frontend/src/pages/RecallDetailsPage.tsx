import { useEffect, useState } from 'react'
import { Link, useLocation, useParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { getRecall } from '../services/recallService'
import type { RecallDetails } from '../types/recall'
import '../styles/recalls.css'

function safeOfficialUrl(value: string | null): string | null {
    if (!value) return null
    try {
        const url = new URL(value)
        return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : null
    } catch { return null }
}

export default function RecallDetailsPage() {
    const { id = '' } = useParams()
    const { apiFetch } = useAuth()
    const location = useLocation()
    const search = (location.state as { recallSearch?: string } | null)?.recallSearch
    const back = typeof search === 'string' && search ? `/recalls?${search}` : '/recalls'
    const [retry, setRetry] = useState(0)
    const key = `${id}:${retry}`
    const [result, setResult] = useState<{ key: string; detail: RecallDetails | null; error: string }>({ key: '', detail: null, error: '' })
    useEffect(() => {
        const controller = new AbortController()
        getRecall(apiFetch, id, controller.signal)
            .then(detail => { if (!controller.signal.aborted) setResult({ key, detail, error: '' }) })
            .catch((error: unknown) => { if (!controller.signal.aborted) setResult({ key, detail: null, error: error instanceof Error ? error.message : 'Unable to load recall.' }) })
        return () => controller.abort()
    }, [apiFetch, id, key])
    const detail = result.detail
    const officialUrl = safeOfficialUrl(detail?.officialUrl ?? null)
    return <section className="recall-module">
        <Link to={back}>← Back to recall search</Link>
        {result.key !== key ? <p role="status">Loading recall details…</p> : result.error || !detail ? <div className="recall-panel" role="alert">
            <h1>Recall unavailable</h1><p className="recall-error">{result.error || 'Recall not found.'}</p>
            <button onClick={() => setRetry(value => value + 1)}>Try again</button>
        </div> : <>
            <header><p className="recall-muted">Official CPSC recall · #{detail.recallNumber || 'Not specified'} · {detail.recallDate || 'Date not specified'}</p><h1>{detail.title}</h1></header>
            {officialUrl && <a href={officialUrl} target="_blank" rel="noopener noreferrer">View original recall notice (opens in new tab) ↗</a>}
            <section className="recall-panel"><h2>Description</h2><p className="recall-preserve">{detail.description || 'Not provided.'}</p></section>
            <section className="recall-panel recall-hazard"><h2>Hazards</h2>{detail.hazards.length ? <ul>{detail.hazards.map(h => <li className="recall-preserve" key={h.hazardId}>{h.hazardDescription}</li>)}</ul> : <p>Not provided.</p>}</section>
            <section className="recall-panel recall-remedy"><h2>Remedies and next steps</h2>{detail.remedies.length ? <ul>{detail.remedies.map(r => <li className="recall-preserve" key={r.remedyId}>{r.remedyDescription}</li>)}</ul> : <p>Not provided.</p>}</section>
            <section className="recall-panel"><h2>Products</h2>{detail.products.length ? detail.products.map(p => <article key={p.recallProductId} className="recall-product">
                <h3>{p.productName || 'Product name not specified'}</h3>
                <dl><dt>Product type</dt><dd>{p.productType || 'Not specified'}</dd><dt>Category ID</dt><dd>{p.categoryId || 'Not specified'}</dd><dt>Number of units</dt><dd>{p.numberOfUnits || 'Not specified'}</dd></dl>
                {p.description && <p className="recall-preserve">{p.description}</p>}
            </article>) : <p>No product information provided.</p>}</section>
            <section className="recall-panel"><h2>Manufacturers</h2>{detail.manufacturers.length ? <ul>{detail.manufacturers.map(m => <li key={m.manufacturerId}>{m.manufacturerName}</li>)}</ul> : <p>Not provided.</p>}</section>
            <section className="recall-panel"><h2>Product identifiers (UPCs)</h2>{detail.upcs.length ? <ul className="recall-upcs">{detail.upcs.map(upc => <li key={upc}>{upc}</li>)}</ul> : <p>No UPCs provided for this recall.</p>}</section>
            <section className="recall-panel"><h2>Consumer contact</h2><p className="recall-preserve">{detail.consumerContact || 'Not provided.'}</p></section>
        </>}
    </section>
}
