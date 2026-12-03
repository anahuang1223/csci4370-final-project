import { useState, useEffect, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

function ProfilePage() {
    const { user, apiFetch, setUser } = useAuth()
    const navigate = useNavigate()

    const [username, setUsername] = useState('')
    const [email, setEmail] = useState('')
    const [profileMessage, setProfileMessage] = useState('')
    const [profileError, setProfileError] = useState('')

    const [currentPassword, setCurrentPassword] = useState('')
    const [newPassword, setNewPassword] = useState('')
    const [confirmNewPassword, setConfirmNewPassword] = useState('')
    const [passwordMessage, setPasswordMessage] = useState('')
    const [passwordError, setPasswordError] = useState('')

    const [deletePassword, setDeletePassword] = useState('')
    const [confirmDeleteChecked, setConfirmDeleteChecked] = useState(false)
    const [deleteError, setDeleteError] = useState('')

    useEffect(() => {
        if (user) {
            setUsername(user.username)
            setEmail(user.email)
        }
    }, [user])

    if (!user) {
        return null
    }

    const handleProfileUpdate = async (e: FormEvent) => {
        e.preventDefault()
        setProfileMessage('')
        setProfileError('')

        const res = await apiFetch('/api/account', {
            method: 'PUT',
            body: JSON.stringify({ username, email }),
        })
        const data = await res.json()

        if (!res.ok) {
            setProfileError(data.message || 'Failed to update profile.')
            return
        }

        setUser(data)
        setProfileMessage('Profile updated successfully.')
    }

    const handlePasswordChange = async (e: FormEvent) => {
        e.preventDefault()
        setPasswordMessage('')
        setPasswordError('')

        if (newPassword !== confirmNewPassword) {
            setPasswordError('New passwords do not match.')
            return
        }

        const res = await apiFetch('/api/account/password', {
            method: 'PUT',
            body: JSON.stringify({ currentPassword, newPassword, confirmNewPassword }),
        })

        if (!res.ok) {
            const data = await res.json()
            setPasswordError(data.message || 'Failed to change password.')
            return
        }

        setCurrentPassword('')
        setNewPassword('')
        setConfirmNewPassword('')
        setPasswordMessage('Password changed successfully.')
    }

    const handleDeleteAccount = async (e: FormEvent) => {
        e.preventDefault()
        setDeleteError('')

        if (!confirmDeleteChecked) {
            setDeleteError('Please check the confirmation box before deleting your account.')
            return
        }

        const res = await apiFetch('/api/account', {
            method: 'DELETE',
            body: JSON.stringify({ password: deletePassword }),
        })

        if (!res.ok) {
            const data = await res.json()
            setDeleteError(data.message || 'Failed to delete account.')
            return
        }

        setUser(null)
        navigate('/login')
    }

    return (
        <div style={{ maxWidth: '640px', display: 'flex', flexDirection: 'column', gap: '2rem' }}>
            <div>
                <h1 style={{ marginBottom: '0.25rem' }}>My Profile</h1>
                <p style={{ color: '#475569', marginTop: 0 }}>
                    User ID: <strong>{user.userId}</strong> &middot; Member since{' '}
                    <strong>{user.createdAt ? new Date(user.createdAt).toLocaleDateString() : 'Today'}</strong>
                </p>
            </div>

            {/* Section 1: Edit Profile */}
            <section style={{ padding: '1.5rem', border: '1px solid #cbd5e1', borderRadius: '8px', background: '#ffffff' }}>
                <h2 style={{ marginTop: 0 }}>Account Information</h2>
                {profileError && <p style={{ color: '#991b1b', background: '#fee2e2', padding: '0.6rem', borderRadius: '6px' }}>{profileError}</p>}
                {profileMessage && <p style={{ color: '#166534', background: '#dcfce7', padding: '0.6rem', borderRadius: '6px' }}>{profileMessage}</p>}

                <form onSubmit={handleProfileUpdate} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                        <span>Username</span>
                        <input
                            type="text"
                            value={username}
                            onChange={(e) => setUsername(e.target.value)}
                            required
                            maxLength={100}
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
                            style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                        />
                    </label>

                    <button
                        type="submit"
                        style={{ alignSelf: 'flex-start', padding: '0.6rem 1.2rem', borderRadius: '6px', border: 'none', background: '#0f172a', color: '#ffffff', cursor: 'pointer' }}
                    >
                        Save Changes
                    </button>
                </form>
            </section>

            {/* Section 2: Change Password */}
            <section style={{ padding: '1.5rem', border: '1px solid #cbd5e1', borderRadius: '8px', background: '#ffffff' }}>
                <h2 style={{ marginTop: 0 }}>Change Password</h2>
                {passwordError && <p style={{ color: '#991b1b', background: '#fee2e2', padding: '0.6rem', borderRadius: '6px' }}>{passwordError}</p>}
                {passwordMessage && <p style={{ color: '#166534', background: '#dcfce7', padding: '0.6rem', borderRadius: '6px' }}>{passwordMessage}</p>}

                <form onSubmit={handlePasswordChange} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                        <span>Current Password</span>
                        <input
                            type="password"
                            value={currentPassword}
                            onChange={(e) => setCurrentPassword(e.target.value)}
                            required
                            autoComplete="current-password"
                            style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                        />
                    </label>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                        <span>New Password (8–72 characters)</span>
                        <input
                            type="password"
                            value={newPassword}
                            onChange={(e) => setNewPassword(e.target.value)}
                            required
                            minLength={8}
                            maxLength={72}
                            autoComplete="new-password"
                            style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                        />
                    </label>

                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                        <span>Confirm New Password</span>
                        <input
                            type="password"
                            value={confirmNewPassword}
                            onChange={(e) => setConfirmNewPassword(e.target.value)}
                            required
                            minLength={8}
                            maxLength={72}
                            autoComplete="new-password"
                            style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #94a3b8' }}
                        />
                    </label>

                    <button
                        type="submit"
                        style={{ alignSelf: 'flex-start', padding: '0.6rem 1.2rem', borderRadius: '6px', border: 'none', background: '#0f172a', color: '#ffffff', cursor: 'pointer' }}
                    >
                        Update Password
                    </button>
                </form>
            </section>

            {/* Section 3: Delete Account */}
            <section style={{ padding: '1.5rem', border: '1px solid #fca5a5', borderRadius: '8px', background: '#fef2f2' }}>
                <h2 style={{ marginTop: 0, color: '#991b1b' }}>Delete Account</h2>
                <p style={{ color: '#7f1d1d', fontSize: '0.95rem' }}>
                    Permanently deletes your account along with your saved products, receipts, and recall matches. Shared recall records are unaffected.
                </p>

                {deleteError && <p style={{ color: '#991b1b', background: '#fee2e2', padding: '0.6rem', borderRadius: '6px' }}>{deleteError}</p>}

                <form onSubmit={handleDeleteAccount} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                    <label style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem' }}>
                        <span>Confirm Current Password</span>
                        <input
                            type="password"
                            value={deletePassword}
                            onChange={(e) => setDeletePassword(e.target.value)}
                            required
                            style={{ padding: '0.55rem', borderRadius: '6px', border: '1px solid #f87171', background: '#ffffff' }}
                        />
                    </label>

                    <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', color: '#7f1d1d' }}>
                        <input
                            type="checkbox"
                            checked={confirmDeleteChecked}
                            onChange={(e) => setConfirmDeleteChecked(e.target.checked)}
                        />
                        <span>I understand this action is permanent and cannot be undone.</span>
                    </label>

                    <button
                        type="submit"
                        style={{ alignSelf: 'flex-start', padding: '0.6rem 1.2rem', borderRadius: '6px', border: 'none', background: '#dc2626', color: '#ffffff', fontWeight: 600, cursor: 'pointer' }}
                    >
                        Delete My Account
                    </button>
                </form>
            </section>
        </div>
    )
}

export default ProfilePage
