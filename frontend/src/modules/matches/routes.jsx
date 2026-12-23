import { lazy } from 'react'
import LazyRoute from '../../app/boundaries/LazyRoute.jsx'
import RequireAuth from '../auth/components/RequireAuth.jsx'

export const matchRoutes = [
  {
    path: 'matches',
    element: (
      <RequireAuth>
        <LazyRoute Component={lazy(() => import('./pages/MatchesPage.jsx'))} />
      </RequireAuth>
    ),
  },
  {
    path: 'matches/:matchId',
    element: (
      <RequireAuth>
        <LazyRoute Component={lazy(() => import('./pages/MatchPage.jsx'))} />
      </RequireAuth>
    ),
  },
]
