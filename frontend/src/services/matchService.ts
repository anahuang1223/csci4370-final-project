import type { MatchCheckSummary, MatchStatus, MultipleNoticeProduct, RecallMatch } from '../types/match'

type ApiFetch = (url: string, options?: RequestInit) => Promise<Response>

const API_URL = '/api/matches'

/**
 * Checks whether an API request was successful.
 * Throws an error with a readable message if it failed.
 */
async function checkResponse(response: Response): Promise<void> {
    if (response.ok) {
        return
    }

    const body = await response.json().catch(() => null) as { message?: string } | null

    switch (response.status) {
        case 401:
            throw new Error('Please log in to view your recall alerts.')
        case 403:
            throw new Error('You are not authorized to perform this action.')
        case 404:
            throw new Error('This alert no longer exists. Refresh the page.')
        case 400:
        case 409:
            throw new Error(body?.message || 'This change is not allowed.')
        default:
            throw new Error('An unexpected error occurred. Please try again.')
    }
}

/**
 * Checks all of the current user's products for potential recalls.
 */
export async function checkForRecalls(apiFetch: ApiFetch): Promise<MatchCheckSummary> {

    const response = await apiFetch(`${API_URL}/check`, {
        method: 'POST'
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Retrieves the current user's matches, optionally filtered by status.
 */
export async function getMatches(apiFetch: ApiFetch, status?: MatchStatus): Promise<RecallMatch[]> {

    const url = status ? `${API_URL}?status=${encodeURIComponent(status)}` : API_URL

    const response = await apiFetch(url, {
        method: 'GET'
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Retrieves the current user's products that match more than one recall.
 */
export async function getMultipleNoticeProducts(apiFetch: ApiFetch): Promise<MultipleNoticeProduct[]> {

    const response = await apiFetch(`${API_URL}/multiple-notices`, {
        method: 'GET'
    })

    await checkResponse(response)

    return response.json()
}

/**
 * Marks a match as reviewed (VIEWED) or DISMISSED.
 */
export async function updateMatchStatus(apiFetch: ApiFetch, matchId: number, status: MatchStatus): Promise<RecallMatch> {

    const response = await apiFetch(`${API_URL}/${matchId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status })
    })

    await checkResponse(response)

    return response.json()
}
