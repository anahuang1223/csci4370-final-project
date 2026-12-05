import type { Product, ProductInput } from './product'

// Represents the receipt processing status.
export type ReceiptStatus = 'PENDING' | 'PROCESSED' | 'FAILED' | 'APPROVED'

// Represents a receipt returned by the receipt history API.
export interface Receipt {
    receiptId: number
    fileName: string
    status: ReceiptStatus
    uploadedAt: string
}

// Represents a product extracted by Gemini.
export interface ExtractedProduct extends ProductInput {
    brand: string | null
    modelNumber: string | null
    upc: string | null
}

// Represents a receipt scan result awaiting confirmation.
export interface ReceiptScanResult extends Receipt {
    extractedProducts: ExtractedProduct[]
}

// Represents a receipt with its saved inventory products.
export interface ReceiptDetails extends Receipt {
    products: Product[]
}