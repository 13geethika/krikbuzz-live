import { Link, NavLink } from 'react-router-dom'

export default function SiteHeader() {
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
        <Link className="header-cta" to="/matches">
          Explore matches <span aria-hidden="true">↗</span>
        </Link>
      </div>
    </header>
  )
}
