import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

function LoginPage() {
    const { login } = useAuth()
    const navigate = useNavigate()

    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState('')
    const [submitting, setSubmitting] = useState(false)

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault()
        setError('')

        if (!email.trim() || !password) {
            setError('Please enter both email and password.')
            return
        }

        setSubmitting(true)
        try {
            await login(email, password)
            navigate('/')
        } catch (err) {
            if (err instanceof Error) {
                setError(err.message)
            } else {
                setError('Invalid email or password.')
            }
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <div style={{ maxWidth: '420px', margin: '4rem auto', padding: '2rem', border: '1px solid #cbd5e1', borderRadius: '8px', background: '#ffffff' }}>
            <h1 style={{ marginTop: 0 }}>Login</h1>
            <p style={{ color: '#475569' }}>Sign in to Product Safety Monitor.</p>

            {error && (
                <div role="alert" style={{ padding: '0.75rem', marginBottom: '1rem', borderRadius: '6px', background: '#fee2e2', color: '#991b1b' }}>
                    {error}
                </div>
            )}

            <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                    <span>Email</span>
                    <input
                        type="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                        autoComplete="email"
                        style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                    />
                </label>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                    <span>Password</span>
                    <input
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                        autoComplete="current-password"
                        style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                    />
                </label>

                <button
                    type="submit"
                    disabled={submitting}
                    style={{ padding: '0.65rem', borderRadius: '6px', border: 'none', background: '#0f172a', color: '#ffffff', fontWeight: 600, cursor: 'pointer' }}
                >
                    {submitting ? 'Signing in...' : 'Sign In'}
                </button>
            </form>

            <p style={{ marginTop: '1.25rem', fontSize: '0.95rem' }}>
                Need an account? <Link to="/register">Register here</Link>
            </p>
        </div>
    )
}

export default LoginPage
