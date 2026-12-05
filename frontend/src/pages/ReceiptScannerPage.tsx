import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import { scanReceipt, confirmReceipt } from '../services/receiptService'
import type { ExtractedProduct, ReceiptScanResult } from '../types/receipt'
import '../styles/receipts.css'

const MAX_FILE_SIZE = 5 * 1024 * 1024

function ReceiptScannerPage() {
    const { apiFetch } = useAuth()
    const [file, setFile] = useState<File | null>(null)
    const [preview, setPreview] = useState('')
    const [scanResult, setScanResult] = useState<ReceiptScanResult | null>(null)
    const [products, setProducts] = useState<ExtractedProduct[]>([])
    const [scanning, setScanning] = useState(false)
    const [confirming, setConfirming] = useState(false)
    const [error, setError] = useState('')
    const [success, setSuccess] = useState('')
    const busy = scanning || confirming

    // Create and release the image preview.
    useEffect(() => {
        if (!file) {
            setPreview('')
            return
        }
        const url = URL.createObjectURL(file)
        setPreview(url)
        return () => URL.revokeObjectURL(url)
    }, [file])

    // Validate the selected receipt image.
    function handleFileChange(selectedFile: File | null) {
        setError('')
        setSuccess('')
        setScanResult(null)
        setProducts([])
        setFile(null)

        if (!selectedFile) {
            return
        }
        if (!['image/jpeg', 'image/png'].includes(selectedFile.type)) {
            setError('Only JPEG and PNG images are supported.')
            return
        }
        if (selectedFile.size > MAX_FILE_SIZE) {
            setError('Receipt image cannot exceed 5 MB.')
            return
        }
        setFile(selectedFile)
    }

    // Send the receipt to Gemini for product extraction.
    async function handleScan() {
        if (!file || busy) {
            return
        }
        setScanning(true)
        setError('')
        setSuccess('')
        setScanResult(null)
        setProducts([])

        try {
            const result = await scanReceipt(apiFetch, file)
            setScanResult(result)
            setProducts(result.extractedProducts)
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unable to scan receipt.')
        } finally {
            setScanning(false)
        }
    }

    // Update an extracted product field.
    function updateProduct(index: number, field: keyof ExtractedProduct, value: string) {
        setProducts(current => current.map((product, i) =>
            i === index ? { ...product, [field]: value } : product
        ))
    }

    function addProduct() {
        setProducts(current => [...current, {
            productName: '',
            brand: null,
            modelNumber: null,
            upc: null
        }])
    }

    function removeProduct(index: number) {
        setProducts(current => current.filter((_, i) => i !== index))
    }

    // Save reviewed products to inventory.
    async function handleConfirm() {
        if (!scanResult || busy) {
            return
        }
        setError('')
        if (products.length === 0) {
            setError('At least one product is required.')
            return
        }
        if (products.some(product => !product.productName.trim())) {
            setError('Every product must have a name.')
            return
        }

        setConfirming(true)
        try {
            const result = await confirmReceipt(apiFetch, scanResult.receiptId, products)
            setSuccess(`${result.products.length} product(s) successfully added to your inventory.`)
            setScanResult(null)
            setProducts([])
            setFile(null)
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Unable to confirm receipt.')
        } finally {
            setConfirming(false)
        }
    }

    return (
        <div className="receipt-page">
            <div className="receipt-page-header">
                <div>
                    <h1>Scan Receipt</h1>
                    <p>Upload a receipt to identify purchased products using AI.</p>
                </div>
                <Link to="/receipts" className="receipt-button secondary">My Receipts</Link>
            </div>

            {error && <div className="receipt-error" role="alert">{error}</div>}
            {success && (
                <div className="receipt-success" role="status">
                    <p>{success}</p>
                    <Link to="/inventory">View My Inventory</Link>
                </div>
            )}

            <section className="receipt-card">
                <h2>Upload Receipt</h2>
                <p>Select a JPEG or PNG image up to 5 MB.</p>
                <p className="receipt-note">
                    Receipt images are sent to Google Gemini for AI processing.
                    Avoid uploading sensitive personal or payment information.
                </p>
                <div className="receipt-upload">
                    <label className="receipt-button secondary">
                        Choose Receipt
                        <input
                            type="file"
                            accept="image/jpeg,image/png"
                            disabled={busy}
                            aria-label="Choose receipt image"
                            onChange={event => {
                                handleFileChange(event.target.files?.[0] ?? null)
                                event.target.value = ''
                            }}
                        />
                    </label>
                    <span>{file?.name ?? 'No receipt selected'}</span>
                </div>
                {preview && (
                    <div className="receipt-preview">
                        <img src={preview} alt="Uploaded receipt preview" />
                    </div>
                )}
                <button
                    type="button"
                    className="receipt-button primary"
                    disabled={!file || busy || !!scanResult}
                    onClick={handleScan}
                >
                    {scanning ? 'Scanning Receipt...' : 'Scan Receipt'}
                </button>
            </section>

            {scanResult && (
                <section className="receipt-card">
                    <h2>Review Extracted Products</h2>
                    <p>Review and correct the AI-generated information before saving.</p>
                    <p className="receipt-note">
                        AI extraction may be inaccurate. Only product names are required.
                        Unconfirmed products are not saved.
                    </p>
                    {products.length === 0 && (
                        <p>No products identified. You can add products manually below.</p>
                    )}
                    {products.map((product, index) => (
                        <div className="receipt-product" key={index}>
                            <div className="receipt-product-header">
                                <h3>Product {index + 1}</h3>
                                <button
                                    type="button"
                                    className="receipt-button danger"
                                    disabled={busy}
                                    onClick={() => removeProduct(index)}
                                >
                                    Remove
                                </button>
                            </div>
                            <div className="receipt-product-fields">
                                <label>
                                    Product name *
                                    <input
                                        value={product.productName}
                                        maxLength={500}
                                        disabled={busy}
                                        onChange={event => updateProduct(index, 'productName', event.target.value)}
                                    />
                                </label>
                                <label>
                                    Brand
                                    <input
                                        value={product.brand ?? ''}
                                        maxLength={255}
                                        disabled={busy}
                                        onChange={event => updateProduct(index, 'brand', event.target.value)}
                                    />
                                </label>
                                <label>
                                    Model number
                                    <input
                                        value={product.modelNumber ?? ''}
                                        maxLength={255}
                                        disabled={busy}
                                        onChange={event => updateProduct(index, 'modelNumber', event.target.value)}
                                    />
                                </label>
                                <label>
                                    UPC
                                    <input
                                        value={product.upc ?? ''}
                                        maxLength={32}
                                        disabled={busy}
                                        onChange={event => updateProduct(index, 'upc', event.target.value)}
                                    />
                                </label>
                            </div>
                        </div>
                    ))}
                    <div className="receipt-actions">
                        <button
                            type="button"
                            className="receipt-button secondary"
                            disabled={busy}
                            onClick={addProduct}
                        >
                            + Add Product
                        </button>
                        <button
                            type="button"
                            className="receipt-button primary"
                            disabled={busy || products.length === 0}
                            onClick={handleConfirm}
                        >
                            {confirming ? 'Saving Products...' : 'Confirm and Save Products'}
                        </button>
                    </div>
                </section>
            )}
        </div>
    )
}

export default ReceiptScannerPage