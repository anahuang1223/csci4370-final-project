/**
 * Represents a product returned by the inventory API.
 */
export interface Product {
    userProductId: number
    productName: string
    brand: string | null
    modelNumber: string | null
    upc: string | null
    addedAt: string
}

/**
 * Represents the product attributes submitted when creating or updating a product.
 */
export interface ProductInput {
    productName: string
    brand?: string | null
    modelNumber?: string | null
    upc?: string | null
}