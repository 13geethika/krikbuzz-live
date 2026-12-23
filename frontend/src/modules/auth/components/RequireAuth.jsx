import { Navigate, useLocation } from 'react-router-dom'
import { PageLoading } from '../../../components/ui/Skeleton.jsx'
import useAuth from '../hooks/useAuth.js'

export default function RequireAuth({ children }) {
  const { isAuthenticated, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return <PageLoading />
  }

  if (!isAuthenticated) {
    const from = `${location.pathname}${location.search}`
    return <Navigate to="/login" state={{ from }} replace />
  }

  return children
}
