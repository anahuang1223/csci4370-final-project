import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { getAllReceipts, getReceiptById } from '../services/receiptService'
import type { Receipt, ReceiptStatus, ReceiptDetails } from '../types/receipt'
import '../styles/receipts.css'

const statuses: ReceiptStatus[] = ['PENDING', 'PROCESSED', 'FAILED', 'APPROVED']

function errorMessage(error: unknown): string {
    return error instanceof Error ? error.message : 'An unexpected error occurred.'
}

function ReceiptsPage() {
    const { apiFetch } = useAuth()
    const [receipts, setReceipts] = useState<Receipt[]>([])
    const [status, setStatus] = useState<ReceiptStatus | ''>('')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [refresh, setRefresh] = useState(0)
    const [selectedId, setSelectedId] = useState<number | null>(null)
    const [details, setDetails] = useState<ReceiptDetails | null>(null)
    const [detailsLoading, setDetailsLoading] = useState(false)
    const [detailsError, setDetailsError] = useState('')

    // Load receipt history whenever the filter changes.
    useEffect(() => {
        let active = true
        async function loadReceipts() {
            setLoading(true)
            setError('')
            try {
                const result = await getAllReceipts(apiFetch, status || undefined)
                if (active) setReceipts(result)
            } catch (error) {
                if (active) setError(errorMessage(error))
            } finally {
                if (active) setLoading(false)
            }
        }
        void loadReceipts()
        return () => { active = false }
    }, [apiFetch, status, refresh])

    // Load the selected receipt and its associated products.
    useEffect(() => {
        if (selectedId === null) return
        let active = true
        async function loadDetails(receiptId: number) {
            setDetailsLoading(true)
            setDetailsError('')
            setDetails(null)
            try {
                const result = await getReceiptById(apiFetch, receiptId)
                if (active) setDetails(result)
            } catch (error) {
                if (active) setDetailsError(errorMessage(error))
            } finally {
                if (active) setDetailsLoading(false)
            }
        }
        void loadDetails(selectedId)
        return () => { active = false }
    }, [apiFetch, selectedId])

    function changeStatus(value: ReceiptStatus | '') {
        setStatus(value)
        setSelectedId(null)
        setDetails(null)
    }

    return (
        <div className="receipt-page">
            <div className="receipt-page-header">
                <div>
                    <h1>My Receipts</h1>
                    <p>View your receipt history and associated products.</p>
                </div>
                <Link to="/receipts/scan" className="receipt-button primary">+ Scan Receipt</Link>
            </div>
            <section className="receipt-card">
                <div className="receipt-filters">
                    <label>
                        Receipt status
                        <select value={status} onChange={event => changeStatus(event.target.value as ReceiptStatus | '')}>
                            <option value="">All statuses</option>
                            {statuses.map(value => <option key={value} value={value}>{value}</option>)}
                        </select>
                    </label>
                    <button className="receipt-button secondary" onClick={() => changeStatus('')}>Clear</button>
                </div>
                {loading ? <p role="status">Loading receipts...</p> : error ? (
                    <div className="receipt-error" role="alert">
                        {error}
                        <div className="receipt-actions">
                            <button className="receipt-button secondary" onClick={() => setRefresh(value => value + 1)}>Retry</button>
                        </div>
                    </div>
                ) : receipts.length === 0 ? (
                    <p>{status ? 'No receipts match this status.' : 'You have no receipts yet. Scan a receipt to get started.'}</p>
                ) : (
                    <>
                        <p>Showing {receipts.length} {receipts.length === 1 ? 'receipt' : 'receipts'}</p>
                        <div className="receipt-table-wrapper">
                            <table className="receipt-table">
                                <thead>
                                    <tr>
                                        {['Receipt ID', 'File name', 'Status', 'Date uploaded', 'Actions'].map(label => <th key={label} scope="col">{label}</th>)}
                                    </tr>
                                </thead>
                                <tbody>
                                    {receipts.map(receipt => (
                                        <tr key={receipt.receiptId}>
                                            <td>#{receipt.receiptId}</td>
                                            <td>{receipt.fileName}</td>
                                            <td><span className={`receipt-status ${receipt.status.toLowerCase()}`}>{receipt.status}</span></td>
                                            <td>{receipt.uploadedAt.slice(0, 10)}</td>
                                            <td>
                                                <button className="receipt-button secondary" onClick={() => setSelectedId(receipt.receiptId)}>
                                                    View Details
                                                </button>
                                            </td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    </>
                )}
            </section>
            {selectedId !== null && (
                <section className="receipt-card">
                    <div className="receipt-product-header">
                        <h2>Receipt Details #{selectedId}</h2>
                        <button className="receipt-button secondary" onClick={() => setSelectedId(null)}>Close</button>
                    </div>
                    {detailsLoading ? <p role="status">Loading receipt details...</p> : detailsError ? (
                        <p className="receipt-error" role="alert">{detailsError}</p>
                    ) : details && (
                        <>
                            <div className="receipt-metadata">
                                <p><strong>File name:</strong> {details.fileName}</p>
                                <p><strong>Status:</strong> <span className={`receipt-status ${details.status.toLowerCase()}`}>{details.status}</span></p>
                                <p><strong>Uploaded:</strong> {details.uploadedAt.replace('T', ' ')}</p>
                            </div>
                            {details.status === 'FAILED' && <p>Receipt processing failed. Scan the image again to retry.</p>}
                            {details.status === 'PENDING' && <p>This receipt has not completed processing.</p>}
                            {details.status === 'PROCESSED' && <p>This receipt has not been confirmed. If you left the review page, scan the receipt again to review its products.</p>}
                            <h3>Associated Products</h3>
                            <p className="receipt-note">These are the current inventory products associated with this receipt.</p>
                            {details.products.length === 0 ? <p>No associated products.</p> : (
                                <div className="receipt-table-wrapper">
                                    <table className="receipt-table">
                                        <thead>
                                            <tr>
                                                {['Product name', 'Brand', 'Model number', 'UPC'].map(label => <th key={label} scope="col">{label}</th>)}
                                            </tr>
                                        </thead>
                                        <tbody>
                                            {details.products.map(product => (
                                                <tr key={product.userProductId}>
                                                    <td>{product.productName}</td>
                                                    <td>{product.brand ?? '—'}</td>
                                                    <td>{product.modelNumber ?? '—'}</td>
                                                    <td>{product.upc ?? '—'}</td>
                                                </tr>
                                            ))}
                                        </tbody>
                                    </table>
                                </div>
                            )}
                            <div className="receipt-actions">
                                <Link to="/inventory" className="receipt-button secondary">View My Inventory</Link>
                            </div>
                        </>
                    )}
                </section>
            )}
        </div>
    )
}

export default ReceiptsPage