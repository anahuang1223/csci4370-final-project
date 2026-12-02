import { createContext, useContext, useEffect, useState, useCallback, type ReactNode } from 'react'

export interface UserProfile {
    user_id: number
    email: string
    username: string
    created_at: string
}

interface AuthContextType {
    user: UserProfile | null
    csrfToken: string
    loading: boolean
    apiFetch: (url: string, options?: RequestInit) => Promise<Response>
    login: (email: string, password: string) => Promise<void>
    register: (email: string, password: string, confirmPassword: string, username: string) => Promise<void>
    logout: () => Promise<void>
    refreshUser: () => Promise<void>
    setUser: (user: UserProfile | null) => void
}

const AuthContext = createContext<AuthContextType | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<UserProfile | null>(null)
    const [csrfToken, setCsrfToken] = useState<string>('')
    const [loading, setLoading] = useState<boolean>(true)

    const fetchFreshCsrfToken = useCallback(async (): Promise<string> => {
        const res = await fetch('/api/auth/csrf', { credentials: 'include' })
        if (!res.ok) {
            throw new Error('Failed to initialize security token.')
        }
        const data = await res.json()
        setCsrfToken(data.csrfToken)
        return data.csrfToken
    }, [])

    const ensureCsrfToken = useCallback(async (): Promise<string> => {
        if (csrfToken) {
            return csrfToken
        }
        return fetchFreshCsrfToken()
    }, [csrfToken, fetchFreshCsrfToken])

    const apiFetch = useCallback(async (url: string, options: RequestInit = {}): Promise<Response> => {
        const method = (options.method || 'GET').toUpperCase()
        const headers = new Headers(options.headers || {})

        if (!headers.has('Content-Type') && options.body) {
            headers.set('Content-Type', 'application/json')
        }

        if (method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
            const token = await ensureCsrfToken()
            headers.set('X-CSRF-TOKEN', token)
        }

        let response = await fetch(url, {
            ...options,
            headers,
            credentials: 'include',
        })

        // If a stale session/CSRF token caused a 403, refresh the token once and retry
        if (response.status === 403 && method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS') {
            const freshToken = await fetchFreshCsrfToken()
            headers.set('X-CSRF-TOKEN', freshToken)
            response = await fetch(url, {
                ...options,
                headers,
                credentials: 'include',
            })
        }

        return response
    }, [ensureCsrfToken, fetchFreshCsrfToken])

    const refreshUser = useCallback(async () => {
        try {
            const res = await fetch('/api/auth/me', { credentials: 'include' })
            if (res.ok) {
                const data = await res.json()
                setUser(data.user)
                if (data.csrfToken) {
                    setCsrfToken(data.csrfToken)
                }
            } else {
                setUser(null)
                await fetchFreshCsrfToken()
            }
        } catch {
            setUser(null)
        } finally {
            setLoading(false)
        }
    }, [fetchFreshCsrfToken])

    useEffect(() => {
        refreshUser()
    }, [refreshUser])

    useEffect(() => {
        if (!loading && user === null) {
            fetchFreshCsrfToken().catch(() => {})
        }
    }, [loading, user, fetchFreshCsrfToken])

    const login = async (email: string, password: string) => {
        const res = await apiFetch('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({ email, password }),
        })
        const data = await res.json()
        if (!res.ok) {
            throw new Error(data.error || 'Login failed.')
        }
        setUser(data.user)
        if (data.csrfToken) {
            setCsrfToken(data.csrfToken)
        }
    }

    const register = async (email: string, password: string, confirmPassword: string, username: string) => {
        const res = await apiFetch('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({ email, password, confirmPassword, username }),
        })
        const data = await res.json()
        if (!res.ok) {
            throw new Error(data.error || 'Registration failed.')
        }
        setUser(data.user)
        if (data.csrfToken) {
            setCsrfToken(data.csrfToken)
        }
    }

    const logout = async () => {
        await apiFetch('/api/auth/logout', { method: 'POST' })
        setUser(null)
        setCsrfToken('')
        await fetchFreshCsrfToken()
    }

    return (
        <AuthContext.Provider
            value={{
                user,
                csrfToken,
                loading,
                apiFetch,
                login,
                register,
                logout,
                refreshUser,
                setUser,
            }}
        >
            {children}
        </AuthContext.Provider>
    )
}

export function useAuth() {
    const context = useContext(AuthContext)
    if (!context) {
        throw new Error('useAuth must be used within an AuthProvider')
    }
    return context
}
