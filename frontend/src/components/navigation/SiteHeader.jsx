import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import useAuth from '../../modules/auth/hooks/useAuth.js'

const FAN_ZONE_HASH = '#fan-zone'

export default function SiteHeader() {
  const { isAuthenticated, isAdmin, user, logout } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const [fanZoneInView, setFanZoneInView] = useState(false)
  const menuRef = useRef(null)
  const fromPath = `${location.pathname}${location.search}`

  useEffect(() => {
    const handleFanZoneVisibility = (event) => {
      setFanZoneInView(Boolean(event.detail?.inView))
    }
    window.addEventListener('krikbuzz:fanzone-visibility', handleFanZoneVisibility)
    return () => {
      window.removeEventListener('krikbuzz:fanzone-visibility', handleFanZoneVisibility)
    }
  }, [])

  const isOnHome = location.pathname === '/'
  const isFanZoneActive = isOnHome && (fanZoneInView || (!('IntersectionObserver' in window) && location.hash === FAN_ZONE_HASH))
  const isDashboardActive = isOnHome && !isFanZoneActive
  const isMatchesActive = location.pathname === '/matches' || location.pathname.startsWith('/matches/')

  useEffect(() => {
    if (!menuOpen) return undefined
    const handlePointerDown = (event) => {
      if (menuRef.current && !menuRef.current.contains(event.target)) {
        setMenuOpen(false)
      }
    }
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') {
        setMenuOpen(false)
      }
    }
    document.addEventListener('mousedown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [menuOpen])

  const handleLogout = () => {
    setMenuOpen(false)
    logout()
    navigate('/', { replace: true })
  }

  return (
    <header className="site-header">
      <div className="header-inner">
        <Link className="brand" to="/" aria-label="Krikbuzz Live home">
          <span className="brand-mark" aria-hidden="true">K</span>
          <span className="brand-name">
            krikbuzz<span>live</span>
          </span>
        </Link>
        {isAuthenticated ? (
          <>
            <nav className="primary-nav" aria-label="Main navigation">
              <Link
                to="/"
                aria-current={isDashboardActive ? 'page' : undefined}
                onClick={() => {
                  if (location.pathname === '/') {
                    window.scrollTo({ top: 0, behavior: 'smooth' })
                  }
                }}
              >
                Dashboard
              </Link>
              <Link
                to="/matches"
                aria-current={isMatchesActive ? 'page' : undefined}
              >
                Explore matches
              </Link>
              <Link
                to="/#fan-zone"
                aria-current={isFanZoneActive ? 'page' : undefined}
              >
                Fan zone
              </Link>
            </nav>
            <div className="profile-menu" ref={menuRef}>
              <button
                type="button"
                className="profile-trigger"
                aria-label="Account menu"
                aria-haspopup="menu"
                aria-expanded={menuOpen}
                onClick={() => setMenuOpen((open) => !open)}
              >
                <svg
                  width="18"
                  height="18"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <circle cx="12" cy="8" r="4" />
                  <path d="M4 20c0-4 3.6-6.5 8-6.5s8 2.5 8 6.5" />
                </svg>
              </button>
              {menuOpen && (
                <div className="profile-dropdown" role="menu" aria-label="User profile">
                  <div className="profile-dropdown__header">
                    <div className="profile-dropdown__name-row">
                      <strong className="profile-dropdown__name">{user.name}</strong>
                      <span className={`role-badge ${isAdmin ? 'role-badge--admin' : ''}`}>
                        {user.role}
                      </span>
                    </div>
                    <span className="profile-dropdown__email">{user.email}</span>
                  </div>
                  <button
                    type="button"
                    role="menuitem"
                    className="profile-dropdown__signout"
                    onClick={handleLogout}
                  >
                    Sign out
                  </button>
                </div>
              )}
            </div>
          </>
        ) : (
          <div className="header-account header-account--guest">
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
