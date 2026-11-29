import { useEffect, useState } from 'react'

function DashboardPage() {
    const [status, setStatus] = useState({
        backend: 'Connecting...',
        database: 'Connecting...',
    })

    useEffect(() => {
        fetch('/api/health')
            .then(response => {
                if (!response.ok) {
                    throw new Error('Connection failed')
                }
                return response.json()
            })
            .then(data => setStatus(data))
            .catch(() => {
                setStatus({
                    backend: 'Connection failed',
                    database: 'Unknown',
                })
            })
    }, [])

    return (
        <>
            <h1>Dashboard</h1>
            <p>Welcome to Product Safety Monitor.</p>

            <section className="status-panel">
                <h2>System Status</h2>
                <p>Frontend: Connected</p>
                <p>Backend: {status.backend}</p>
                <p>Database: {status.database}</p>
            </section>
        </>
    )
}

export default DashboardPage