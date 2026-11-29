import { NavLink } from 'react-router-dom'

function Sidebar() {
    return (
        <aside className="sidebar">
            <nav className="sidebar-nav" aria-label="Main navigation">
                <NavLink to="/" end className="sidebar-link">
                    Dashboard
                </NavLink>

                <NavLink to="/inventory" className="sidebar-link">
                    My Inventory
                </NavLink>

                <NavLink to="/recalls" className="sidebar-link">
                    Search Recalls
                </NavLink>

                <NavLink to="/receipts/scan" className="sidebar-link">
                    Scan Receipt
                </NavLink>

                <NavLink to="/receipts" end className="sidebar-link">
                    My Receipts
                </NavLink>

                <NavLink to="/alerts" className="sidebar-link">
                    Recall Alerts
                </NavLink>

                <NavLink to="/analytics" className="sidebar-link">
                    Analytics
                </NavLink>

                <NavLink to="/profile" className="sidebar-link">
                    Profile
                </NavLink>
            </nav>
        </aside>
    )
}

export default Sidebar