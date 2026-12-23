import { lazy } from 'react'
import LazyRoute from '../../app/boundaries/LazyRoute.jsx'

export const authRoutes = [
  {
    path: 'login',
    element: <LazyRoute Component={lazy(() => import('./pages/AuthPage.jsx'))} props={{ mode: 'login' }} />,
  },
  {
    path: 'signup',
    element: <LazyRoute Component={lazy(() => import('./pages/AuthPage.jsx'))} props={{ mode: 'signup' }} />,
  },
]
