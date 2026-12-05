import type { RecallDetails, RecallFilters, RecallSummary } from '../types/recall'

type ApiFetch = (url: string, options?: RequestInit) => Promise<Response>

async function getJson<T>(apiFetch: ApiFetch, url: string, signal: AbortSignal): Promise<T> {
    const response = await apiFetch(url, { signal })
    if (!response.ok) {
        if (response.status === 401) {
            throw new Error('Your session has expired. Please sign in again.')
        }
        const body = await response.json().catch(() => null) as { message?: string } | null
        throw new Error(body?.message || `Request failed (${response.status}).`)
    }
    return await response.json() as T
}

export function searchRecalls(apiFetch: ApiFetch, filters: RecallFilters, signal: AbortSignal) {
    const params = new URLSearchParams()
    for (const [key, value] of Object.entries(filters)) {
        if (value.trim()) params.set(key, value.trim())
    }
    const query = params.toString()
    return getJson<RecallSummary[]>(apiFetch, `/api/recalls${query ? `?${query}` : ''}`, signal)
}

export function getRecall(apiFetch: ApiFetch, id: string, signal: AbortSignal) {
    return getJson<RecallDetails>(apiFetch, `/api/recalls/${encodeURIComponent(id)}`, signal)
}
