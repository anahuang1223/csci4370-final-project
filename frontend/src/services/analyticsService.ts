import type { Analytics } from '../types/analytics'

type ApiFetch = (url: string, options?: RequestInit) => Promise<Response>

const API_URL = '/api/analytics'

// Retrieves analytics statistics for the current user
export async function getAnalytics(apiFetch: ApiFetch): Promise<Analytics> {
    const response = await apiFetch(API_URL, {
        method: 'GET'
    })

    // Handles unsuccessful responses
    if (!response.ok) {
        switch (response.status) {
            case 401:
                throw new Error('Please log in to access your analytics.')
            case 403:
                throw new Error('You are not authorized to perform this action.')
            default:
                throw new Error('An unexpected error occurred. Please try again.')
        }
    }

    return response.json()
}