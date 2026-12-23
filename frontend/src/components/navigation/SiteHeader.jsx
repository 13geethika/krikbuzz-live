import { Link, NavLink, useLocation } from 'react-router-dom'
import useAuth from '../../modules/auth/hooks/useAuth.js'

export default function SiteHeader() {
  const { isAuthenticated, isAdmin, user, logout } = useAuth()
  const location = useLocation()
  const fromPath = `${location.pathname}${location.search}`

  return (
    <header className="site-header">
      <div className="header-inner">
        <Link className="brand" to="/" aria-label="Krikbuzz Live home">
          <span className="brand-mark" aria-hidden="true">K</span>
          <span className="brand-name">
            krikbuzz<span>live</span>
          </span>
        </Link>
        <nav className="primary-nav" aria-label="Main navigation">
          <NavLink to="/" end>Dashboard</NavLink>
          <NavLink to="/matches">Matches</NavLink>
          <a href="/#fan-zone">Fan zone</a>
        </nav>
        {isAuthenticated ? (
          <div className="header-account">
            <div className="header-account__identity" title={user.email}>
              <span className="header-account__name">{user.name}</span>
              <span className={`role-badge ${isAdmin ? 'role-badge--admin' : ''}`}>
                {user.role}
              </span>
            </div>
            <button type="button" className="header-cta" onClick={logout}>
              Sign out
            </button>
          </div>
        ) : (
          <div className="header-account">
            <Link className="header-auth-link" to="/login" state={{ from: fromPath }}>
              Sign in
            </Link>
            <Link className="header-cta" to="/signup" state={{ from: fromPath }}>
              Sign up <span aria-hidden="true">↗</span>
            </Link>
          </div>
        )}
      </div>
    </header>
  )
}
