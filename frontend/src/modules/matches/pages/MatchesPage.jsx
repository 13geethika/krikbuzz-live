import { Link } from 'react-router-dom'
import EmptyState from '../../../components/ui/EmptyState.jsx'
import ErrorState from '../../../components/ui/ErrorState.jsx'
import PageHeader from '../../../components/ui/PageHeader.jsx'
import MatchGroup from '../components/MatchGroup.jsx'
import useMatchData from '../../live-score/hooks/useMatchData.js'

export default function MatchesPage() {
  const data = useMatchData()
  const live = data.matches.filter((match) => match.status === 'LIVE')
  const upcoming = data.matches.filter((match) => (
    ['UPCOMING', 'SCHEDULED', 'FIXTURE'].includes(match.status)
  ))
  const completed = data.matches.filter((match) => (
    ['COMPLETED', 'ARCHIVED'].includes(match.status)
  ))
  const knownMatches = new Set([...live, ...upcoming, ...completed].map((match) => match.id))
  const otherMatches = data.matches.filter((match) => !knownMatches.has(match.id))

  return (
    <div className="matches-page page-wrap">
      <PageHeader
        eyebrow="The match centre"
        title="All matches"
        description="Live scores and match history available from the Krikbuzz API."
        action={<Link className="button button--quiet" to="/">Back to dashboard</Link>}
      />

      {data.status === 'error' && (
        <ErrorState
          title="Match list could not be refreshed"
          description={data.error}
          onRetry={data.retry}
        />
      )}
      {data.status === 'empty' && (
        <EmptyState
          title="No matches available"
          description="The match API has not returned any matches."
        />
      )}
      {!(data.status === 'error' && data.matches.length === 0) && (
        <div className="matches-page__groups">
        <MatchGroup
          title="Live"
          matches={live}
          loading={data.status === 'loading' && data.matches.length === 0}
          emptyTitle="No live matches"
          emptyDescription="There are no live matches in the current API response."
        />
        <MatchGroup
          title="Upcoming"
          matches={upcoming}
          loading={data.status === 'loading' && data.matches.length === 0}
          emptyTitle="No upcoming fixtures"
          emptyDescription="The current API does not include scheduled fixtures."
        />
        <MatchGroup
          title="Completed"
          matches={completed}
          loading={data.status === 'loading' && data.matches.length === 0}
          emptyTitle="No completed matches"
          emptyDescription="Final scores will appear here when the API provides them."
        />
        {otherMatches.length > 0 && (
          <MatchGroup
            title="Other"
            matches={otherMatches}
            emptyTitle="No other matches"
            emptyDescription="No other matches were returned."
          />
        )}
        </div>
      )}
    </div>
  )
}
