import EmptyState from '../../../components/ui/EmptyState.jsx'
import MatchCard from './MatchCard.jsx'
import { MatchCardSkeleton } from '../../../components/ui/Skeleton.jsx'

export default function MatchGroup({
  title,
  matches,
  loading = false,
  emptyTitle,
  emptyDescription,
}) {
  const headingId = `match-group-${title.toLowerCase().replace(/\s+/g, '-')}-title`
  return (
    <section className="match-group" aria-labelledby={headingId}>
      <div className="section-heading">
        <div>
          <p className="eyebrow">Match schedule</p>
          <h2 id={headingId}>{title}</h2>
        </div>
        {!loading && (
          <span className="section-heading__count">
            {matches.length === 1 ? '1 match' : `${matches.length} matches`}
          </span>
        )}
      </div>
      {loading ? (
        <div className="match-grid" aria-label="Loading matches">
          <MatchCardSkeleton />
          <MatchCardSkeleton />
        </div>
      ) : matches.length ? (
        <div className="match-grid">
          {matches.map((match) => <MatchCard key={match.id} match={match} />)}
        </div>
      ) : (
        <EmptyState title={emptyTitle} description={emptyDescription} />
      )}
    </section>
  )
}
