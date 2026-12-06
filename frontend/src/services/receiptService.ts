import type { ProductInput } from '../types/product'
import type { Receipt, ReceiptStatus, ReceiptScanResult, ReceiptDetails } from '../types/receipt'

type ApiFetch = (url: string, options?: RequestInit) => Promise<Response>

const API_URL = '/api/receipts'

// Check the API response and return an appropriate error message.
async function checkResponse(response: Response): Promise<void> {
    if (response.ok) {
        return
    }

    const messages: Record<number, string> = {
        400: 'Invalid receipt or product information.',
        401: 'Please log in to access your receipts.',
        403: 'You are not authorized to perform this action.',
        404: 'Receipt not found.',
        409: 'This receipt cannot be confirmed.',
        413: 'Receipt image cannot exceed 5 MB.',
        415: 'Only JPEG and PNG images are supported.',
        502: 'Unable to scan receipt. Please try again.'
    }

    let message = messages[response.status] || 'An unexpected error occurred. Please try again.'
    const data = await response.json().catch(() => null)
    if (data && typeof data.message === 'string' && response.status < 500) {
        message = data.message
    }
    throw new Error(message)
}

// Upload a receipt image for AI extraction.
export async function scanReceipt(apiFetch: ApiFetch, file: File): Promise<ReceiptScanResult> {
    const formData = new FormData()
    formData.append('file', file)

    const response = await apiFetch(`${API_URL}/scan`, {
        method: 'POST',
        body: formData
    })

    await checkResponse(response)
    return response.json()
}

// Confirm reviewed products and save them to inventory.
export async function confirmReceipt(apiFetch: ApiFetch, receiptId: number, products: ProductInput[]): Promise<ReceiptDetails> {
    const response = await apiFetch(`${API_URL}/${receiptId}/confirm`, {
        method: 'POST',
        body: JSON.stringify({ products })
    })

    await checkResponse(response)
    return response.json()
}

// Retrieve receipt history with optional status filtering.
export async function getAllReceipts(apiFetch: ApiFetch, status?: ReceiptStatus): Promise<Receipt[]> {
    const params = new URLSearchParams()
    if (status) {
        params.set('status', status)
    }

    const queryString = params.toString()
    const url = queryString ? `${API_URL}?${queryString}` : API_URL
    const response = await apiFetch(url, {
        method: 'GET'
    })

    await checkResponse(response)
    return response.json()
}

// Retrieve a receipt and its associated products.
export async function getReceiptById(apiFetch: ApiFetch, receiptId: number): Promise<ReceiptDetails> {
    const response = await apiFetch(`${API_URL}/${receiptId}`, {
        method: 'GET'
    })

    await checkResponse(response)
    return response.json()
}