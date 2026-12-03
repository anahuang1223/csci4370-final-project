import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

function RegisterPage() {
    const { register } = useAuth()
    const navigate = useNavigate()

    const [username, setUsername] = useState('')
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [confirmPassword, setConfirmPassword] = useState('')
    const [error, setError] = useState('')
    const [submitting, setSubmitting] = useState(false)

    const handleSubmit = async (e: FormEvent) => {
        e.preventDefault()
        setError('')

        if (!username.trim()) {
            setError('Username is required.')
            return
        }
        if (password.length < 8) {
            setError('Password must be at least 8 characters long.')
            return
        }
        if (password !== confirmPassword) {
            setError('Passwords do not match.')
            return
        }

        setSubmitting(true)
        try {
            await register(email, password, confirmPassword, username)
            navigate('/login')
        } catch (err) {
            if (err instanceof Error) {
                setError(err.message)
            } else {
                setError('Registration failed.')
            }
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <div style={{ maxWidth: '420px', margin: '4rem auto', padding: '2rem', border: '1px solid #cbd5e1', borderRadius: '8px', background: '#ffffff' }}>
            <h1 style={{ marginTop: 0 }}>Register</h1>
            <p style={{ color: '#475569' }}>Create a new Product Safety Monitor account.</p>

            {error && (
                <div role="alert" style={{ padding: '0.75rem', marginBottom: '1rem', borderRadius: '6px', background: '#fee2e2', color: '#991b1b' }}>
                    {error}
                </div>
            )}

            <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                    <span>Username</span>
                    <input
                        type="text"
                        value={username}
                        onChange={(e) => setUsername(e.target.value)}
                        required
                        maxLength={100}
                        autoComplete="username"
                        style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                    />
                </label>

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
                    <span>Password (8–72 characters)</span>
                    <input
                        type="password"
                        value={password}
                        onChange={(e) => setPassword(e.target.value)}
                        required
                        minLength={8}
                        maxLength={72}
                        autoComplete="new-password"
                        style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                    />
                </label>

                <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                    <span>Confirm Password</span>
                    <input
                        type="password"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        required
                        minLength={8}
                        maxLength={72}
                        autoComplete="new-password"
                        style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                    />
                </label>

                <button
                    type="submit"
                    disabled={submitting}
                    style={{ padding: '0.65rem', borderRadius: '6px', border: 'none', background: '#0f172a', color: '#ffffff', fontWeight: 600, cursor: 'pointer' }}
                >
                    {submitting ? 'Creating account...' : 'Create Account'}
                </button>
            </form>

            <p style={{ marginTop: '1.25rem', fontSize: '0.95rem' }}>
                Already have an account? <Link to="/login">Sign in</Link>
            </p>
        </div>
    )
}

export default RegisterPage
