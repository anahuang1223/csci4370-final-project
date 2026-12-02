import { useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import '../styles/layout.css'

function Navbar() {
    const { user, logout } = useAuth()
    const navigate = useNavigate()

    const handleLogout = async () => {
        await logout()
        navigate('/login')
    }

    return (
        <header className="navbar" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div className="navbar-brand">
                <span className="navbar-title">
                    Product Safety Monitor
                </span>

                <span className="navbar-subtitle">
                    AI-Powered Product Recall Checker
                </span>
            </div>

            {user && (
                <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
                    <span style={{ fontSize: '0.9rem', color: '#e2e8f0' }}>
                        Signed in as <strong>{user.username}</strong>
                    </span>
                    <button
                        type="button"
                        onClick={handleLogout}
                        style={{
                            padding: '0.4rem 0.85rem',
                            borderRadius: '6px',
                            border: '1px solid #94a3b8',
                            background: 'transparent',
                            color: '#ffffff',
                            cursor: 'pointer',
                        }}
                    >
                        Logout
                    </button>
                </div>
            )}
        </header>
    )
}

export default Navbar
