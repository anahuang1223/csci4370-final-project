import { useNavigate } from 'react-router-dom'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import type { Product, ProductInput } from '../types/product'
import { getAllProducts, createProduct, updateProduct, deleteProduct } from '../services/productService'
import '../styles/inventory.css'

const emptyForm = { productName: '', brand: '', modelNumber: '', upc: '' }

function errorMessage(error: unknown): string {
    return error instanceof Error ? error.message : 'An unexpected error occurred.'
}

/** Retrieves a fresh CSRF token before a modifying request. */
async function getCsrfToken(): Promise<string> {
    const response = await fetch('/api/auth/csrf', { credentials: 'same-origin' })
    if (!response.ok) {
        throw new Error('Unable to obtain a security token. Please log in and try again.')
    }
    const data = await response.json()
    if (typeof data.csrfToken !== 'string' || !data.csrfToken) {
        throw new Error('The security token is unavailable.')
    }
    return data.csrfToken
}

function InventoryPage() {
    const [products, setProducts] = useState<Product[]>([])
    const [brands, setBrands] = useState<string[]>([])
    const [search, setSearch] = useState('')
    const [q, setQ] = useState('')
    const [brand, setBrand] = useState('')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')
    const [actionError, setActionError] = useState('')
    const [message, setMessage] = useState('')
    const [refresh, setRefresh] = useState(0)
    const [formOpen, setFormOpen] = useState(false)
    const [editingId, setEditingId] = useState<number | null>(null)
    const [form, setForm] = useState({ ...emptyForm })
    const [saving, setSaving] = useState(false)
    const navigate = useNavigate()

    // Loads products whenever the applied filters or refresh counter change.
    useEffect(() => {
        let active = true
        async function loadProducts() {
            setLoading(true)
            setError('')
            try {
                const [filtered, all] = await Promise.all([
                    getAllProducts(q, brand),
                    getAllProducts()
                ])
                if (!active) return
                setProducts(filtered)
                setBrands([...new Set(all.flatMap(product => product.brand ? [product.brand] : []))].sort((a, b) => a.localeCompare(b)))
            } catch (error) {
                if (active) setError(errorMessage(error))
            } finally {
                if (active) setLoading(false)
            }
        }
        void loadProducts()
        return () => { active = false }
    }, [q, brand, refresh])

    function openAddForm() {
        setEditingId(null)
        setForm({ ...emptyForm })
        setActionError('')
        setMessage('')
        setFormOpen(true)
    }

    function openEditForm(product: Product) {
        setEditingId(product.userProductId)
        setForm({ productName: product.productName, brand: product.brand ?? '', modelNumber: product.modelNumber ?? '', upc: product.upc ?? '' })
        setActionError('')
        setMessage('')
        setFormOpen(true)
    }

    async function saveProduct(event: FormEvent<HTMLFormElement>) {
        event.preventDefault()
        if (saving) return
        setActionError('')
        setMessage('')
        if (!form.productName.trim()) {
            setActionError('Product name is required.')
            return
        }
        const input: ProductInput = {
            productName: form.productName.trim(),
            brand: form.brand.trim() || null,
            modelNumber: form.modelNumber.trim() || null,
            upc: form.upc.trim() || null
        }
        setSaving(true)
        try {
            const token = await getCsrfToken()
            if (editingId === null) {
                await createProduct(input, token)
                setMessage('Product added successfully.')
            } else {
                await updateProduct(editingId, input, token)
                setMessage('Product updated successfully. Changed product details may require a new recall check.')
            }
            setFormOpen(false)
            setRefresh(value => value + 1)
        } catch (error) {
            setActionError(errorMessage(error))
        } finally {
            setSaving(false)
        }
    }

    async function removeProduct(product: Product) {
        if (saving || !window.confirm(`Delete ${product.productName}? Associated recall matches will also be removed.`)) return
        setSaving(true)
        setActionError('')
        setMessage('')
        try {
            await deleteProduct(product.userProductId, await getCsrfToken())
            if (editingId === product.userProductId) setFormOpen(false)
            setMessage('Product deleted successfully.')
            setRefresh(value => value + 1)
        } catch (error) {
            setActionError(errorMessage(error))
        } finally {
            setSaving(false)
        }
    }

    return (
        <section className="inventory-page">
            <header className="inventory-heading">
                <div><h1>My Inventory</h1><p>Manage the products you own.</p></div>
                <button className="inventory-primary" onClick={openAddForm} disabled={saving || loading || !!error}>+ Add Product</button>
            </header>
            {message && <p className="inventory-success" role="status">{message}</p>}
            {actionError && <p className="inventory-error" role="alert">{actionError}</p>}
            {formOpen && (
                <form className="inventory-panel inventory-form" onSubmit={saveProduct}>
                    <h2>{editingId === null ? 'Add Product' : 'Edit Product'}</h2>
                    <div className="inventory-fields">
                        {([{ key: 'productName', label: 'Product name', max: 500 }, { key: 'brand', label: 'Brand', max: 255 }, { key: 'modelNumber', label: 'Model number', max: 255 }, { key: 'upc', label: 'UPC', max: 32 }] as const).map(field => (
                            <label key={field.key}>{field.label}{field.key === 'productName' ? ' *' : ''}
                                <input value={form[field.key]} maxLength={field.max} required={field.key === 'productName'} disabled={saving} onChange={event => setForm(previous => ({ ...previous, [field.key]: event.target.value }))} />
                            </label>
                        ))}
                    </div>
                    <div className="inventory-actions">
                        <button className="inventory-primary" disabled={saving} type="submit">{saving ? 'Saving...' : 'Save Product'}</button>
                        <button type="button" disabled={saving} onClick={() => { setFormOpen(false); setActionError('') }}>Cancel</button>
                    </div>
                </form>
            )}
            <div className="inventory-panel">
                <form className="inventory-filters" onSubmit={event => { event.preventDefault(); setQ(search.trim()) }}>
                    <label>Search products<input type="search" placeholder="Name, brand, model or UPC" value={search} onChange={event => setSearch(event.target.value)} /></label>
                    <label>Brand<select value={brand} onChange={event => setBrand(event.target.value)}><option value="">All brands</option>{brand && !brands.includes(brand) && <option value={brand}>{brand}</option>}{brands.map(value => <option key={value} value={value}>{value}</option>)}</select></label>
                    <button className="inventory-primary" type="submit">Search</button>
                    <button type="button" onClick={() => { setSearch(''); setQ(''); setBrand('') }}>Clear</button>
                </form>
                {loading ? <p role="status">Loading products...</p> : error ? (
                    <div role="alert" className="inventory-error">
                        {error}

                        {error === 'Please log in to access your inventory.' ? (
                            <button onClick={() => navigate('/login')}>
                                Log In
                            </button>
                        ) : (
                            <button onClick={() => setRefresh(value => value + 1)}>
                                Retry
                            </button>
                        )}
                    </div>
                ) : products.length === 0 ? <p className="inventory-empty">{q || brand ? 'No products match your filters.' : 'Your inventory is empty. Add a product to get started.'}</p> : (
                    <>
                        <p className="inventory-count">Showing {products.length} {products.length === 1 ? 'product' : 'products'}</p>
                        <div className="inventory-table-wrapper"><table className="inventory-table">
                            <thead><tr>{['Product name', 'Brand', 'Model number', 'UPC', 'Date added', 'Actions'].map(label => <th key={label} scope="col">{label}</th>)}</tr></thead>
                            <tbody>{products.map(product => <tr key={product.userProductId}>
                                <td>{product.productName}</td><td>{product.brand ?? '—'}</td><td>{product.modelNumber ?? '—'}</td><td>{product.upc ?? '—'}</td><td>{product.addedAt.slice(0, 10)}</td>
                                <td><div className="inventory-actions"><button disabled={saving} onClick={() => openEditForm(product)} aria-label={`Edit ${product.productName}`}>Edit</button><button className="inventory-danger" disabled={saving} onClick={() => void removeProduct(product)} aria-label={`Delete ${product.productName}`}>Delete</button></div></td>
                            </tr>)}</tbody>
                        </table></div>
                    </>
                )}
            </div>
        </section>
    )
}

export default InventoryPage