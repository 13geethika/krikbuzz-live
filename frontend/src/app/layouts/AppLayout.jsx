import { Outlet } from 'react-router-dom'
import SiteHeader from '../../components/navigation/SiteHeader.jsx'
import SiteFooter from '../../components/navigation/SiteFooter.jsx'

export default function AppLayout() {
  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <SiteHeader />
      <main className="app-main" id="main-content">
        <Outlet />
      </main>
      <SiteFooter />
    </div>
  )
}
