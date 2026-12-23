import { lazy } from 'react'
import LazyRoute from '../../app/boundaries/LazyRoute.jsx'

export const homeRoutes = [
  {
    index: true,
    element: <LazyRoute Component={lazy(() => import('./pages/HomeEntry.jsx'))} />,
  },
]
