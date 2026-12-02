import type { Analytics } from '../types/analytics'

const API_URL = '/api/analytics'

// Retrieves analytics statistics for the current user
export async function getAnalytics(): Promise<Analytics> {
    const response = await fetch(API_URL, {
        method: 'GET',
        credentials: 'same-origin'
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