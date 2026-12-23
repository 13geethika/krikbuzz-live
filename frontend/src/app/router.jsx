import { createBrowserRouter } from 'react-router-dom'
import { lazy } from 'react'
import AppLayout from './layouts/AppLayout.jsx'
import LazyRoute from './boundaries/LazyRoute.jsx'
import { authRoutes } from '../modules/auth/routes.jsx'
import { homeRoutes } from '../modules/home/routes.jsx'
import { matchRoutes } from '../modules/matches/routes.jsx'

export const appRoutes = [
  {
    path: '/',
    element: <AppLayout />,
    children: [
      ...homeRoutes,
      ...matchRoutes,
      ...authRoutes,
      {
        path: '*',
        element: <LazyRoute Component={lazy(() => import('./pages/NotFoundPage.jsx'))} />,
      },
    ],
  },
]

export const router = createBrowserRouter(appRoutes)
