import { Suspense } from 'react'
import AppErrorBoundary from './AppErrorBoundary.jsx'
import { PageLoading } from '../../components/ui/Skeleton.jsx'

export default function LazyRoute({ Component, props = {} }) {
  return (
    <AppErrorBoundary>
      <Suspense fallback={<PageLoading />}>
        <Component {...props} />
      </Suspense>
    </AppErrorBoundary>
  )
}
