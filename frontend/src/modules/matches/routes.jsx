import { lazy } from 'react'
import LazyRoute from '../../app/boundaries/LazyRoute.jsx'

export const matchRoutes = [
  {
    path: 'matches',
    element: <LazyRoute Component={lazy(() => import('./pages/MatchesPage.jsx'))} />,
  },
  {
    path: 'matches/:matchId',
    element: <LazyRoute Component={lazy(() => import('./pages/MatchPage.jsx'))} />,
  },
]
