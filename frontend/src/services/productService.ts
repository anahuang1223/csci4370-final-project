import type { Product, ProductInput } from '../types/product'

const API_URL = '/api/products'

/**
 * Checks whether an API request was successful.
 * Throws an error if the request failed.
 */
async function checkResponse(response: Response): Promise<void> {
    if (response.ok) {
        return
    }

    switch (response.status) {
        case 400:
            throw new Error('Invalid product information.')
        case 401:
            throw new Error('Please log in to access your inventory.')
        case 403:
            throw new Error('You are not authorized to perform this action.')
        case 404:
            throw new Error('Product not found.')
        default:
            throw new Error('An unexpected error occurred. Please try again.')
    }
}

/**
 * Retrieves the current user's products with optional
 * search and brand filters.
 */
export async function getAllProducts(q?: string, brand?: string): Promise<Product[]> {

    // Builds the optional query parameters
    const params = new URLSearchParams()

    if (q && q.trim()) {
        params.set('q', q.trim())
    }

    if (brand && brand.trim()) {
        params.set('brand', brand.trim())
    }

    // Builds the request URL
    const queryString = params.toString()
    const url = queryString ? `${API_URL}?${queryString}` : API_URL

    // Retrieves the user's products
    const response = await fetch(url, {
        method: 'GET',
        credentials: 'same-origin'
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Retrieves a specific product belonging to the current user.
 */
export async function getProductById(userProductId: number): Promise<Product> {

    // Retrieves the requested product
    const response = await fetch(`${API_URL}/${userProductId}`, {
        method: 'GET',
        credentials: 'same-origin'
    })

    await checkResponse(response)

    return response.json()
}


/**
 * Creates a new product for the current user.
 */
export async function createProduct(product: ProductInput, csrfToken: string): Promise<Product> {

    // Submits the new product attributes
    const response = await fetch(API_URL, {
        method: 'POST',
        credentials: 'same-origin',
        headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': csrfToken
        },
        body: JSON.stringify(product)
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Updates a product belonging to the current user.
 */
export async function updateProduct(userProductId: number, product: ProductInput, csrfToken: string): Promise<Product> {

    // Submits the updated product attributes
    const response = await fetch(`${API_URL}/${userProductId}`, {
        method: 'PUT',
        credentials: 'same-origin',
        headers: {
            'Content-Type': 'application/json',
            'X-CSRF-Token': csrfToken
        },
        body: JSON.stringify(product)
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Deletes a product belonging to the current user.
 */
export async function deleteProduct(userProductId: number, csrfToken: string): Promise<void> {

    // Deletes the requested product
    const response = await fetch(`${API_URL}/${userProductId}`, {
        method: 'DELETE',
        credentials: 'same-origin',
        headers: {
            'X-CSRF-Token': csrfToken
        }
    })

    await checkResponse(response)
}

