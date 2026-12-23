import { PageLoading } from '../../../components/ui/Skeleton.jsx'
import useAuth from '../../auth/hooks/useAuth.js'
import HomePage from './HomePage.jsx'
import LandingPage from './LandingPage.jsx'

export default function HomeEntry() {
  const { isAuthenticated, loading } = useAuth()

  if (loading) {
    return <PageLoading />
  }

  return isAuthenticated ? <HomePage /> : <LandingPage />
}
