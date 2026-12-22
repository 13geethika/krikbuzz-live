function SkeletonLine({ className = '' }) {
  return <span className={`skeleton-line ${className}`.trim()} aria-hidden="true" />
}

export function PageLoading({ label = 'Loading page' }) {
  return (
    <div className="page-loading" role="status" aria-label={label}>
      <span className="page-loading__spinner" aria-hidden="true" />
      <span>{label}</span>
    </div>
  )
}

export function MatchCardSkeleton() {
  return (
    <div className="match-card-skeleton" aria-hidden="true">
      <SkeletonLine className="skeleton-line--short" />
      <SkeletonLine className="skeleton-line--title" />
      <div className="match-card-skeleton__teams">
        <SkeletonLine />
        <SkeletonLine />
      </div>
    </div>
  )
}

export function ScoreboardSkeleton() {
  return (
    <div className="scoreboard-skeleton" role="status" aria-label="Loading scoreboard">
      <SkeletonLine className="skeleton-line--short" />
      <SkeletonLine className="skeleton-line--score" />
      <SkeletonLine className="skeleton-line--medium" />
    </div>
  )
}

export function ContentSkeleton({ rows = 3 }) {
  return (
    <div className="content-skeleton" role="status" aria-label="Loading content">
      {Array.from({ length: rows }, (_, index) => (
        <SkeletonLine key={index} className={index === 0 ? 'skeleton-line--medium' : ''} />
      ))}
    </div>
  )
}
