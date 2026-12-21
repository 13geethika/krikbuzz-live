import { Link } from 'react-router-dom'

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
          <a href="/#vision">Our vision</a>
          <a href="/#roadmap">Roadmap</a>
        </nav>
        <a className="header-cta" href="/#connection">
          Check connection <span aria-hidden="true">↗</span>
        </a>
      </div>
    </header>
  )
}
