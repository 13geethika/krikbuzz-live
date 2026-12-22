import { Link } from 'react-router-dom'
import HealthStatus from '../../../components/feedback/HealthStatus.jsx'
import EmptyState from '../../../components/ui/EmptyState.jsx'
import ErrorState from '../../../components/ui/ErrorState.jsx'
import { MatchCardSkeleton } from '../../../components/ui/Skeleton.jsx'
import useBackendHealth from '../../../hooks/useBackendHealth.js'
import MatchGroup from '../../matches/components/MatchGroup.jsx'
import FeaturedMatch from '../components/FeaturedMatch.jsx'
import useMatchData from '../../live-score/hooks/useMatchData.js'
import RecentDeliveries from '../../live-score/components/RecentDeliveries.jsx'

export default function HomePage() {
  const health = useBackendHealth()
  const matchData = useMatchData()
  const liveMatches = matchData.matches.filter((match) => match.status === 'LIVE')
  const upcomingMatches = matchData.matches.filter((match) => (
    ['UPCOMING', 'SCHEDULED', 'FIXTURE'].includes(match.status)
  ))
  const recentResults = matchData.matches.filter((match) => (
    ['COMPLETED', 'ARCHIVED'].includes(match.status)
  ))
  const liveMatch = liveMatches.find((match) => match.id === 'demo')
    ?? liveMatches[0]
    ?? matchData.matches.find((match) => match.id === 'demo')
    ?? null

  return (
    <div className="home-page page-wrap">
      <section className="home-featured" id="live-matches" aria-labelledby="live-matches-title">
        <div className="section-heading">
          <div>
            <p className="eyebrow">On the field</p>
            <h2 id="live-matches-title">The live picture</h2>
          </div>
          <Link className="text-link" to="/matches">All matches <span aria-hidden="true">↗</span></Link>
        </div>
        {matchData.status === 'loading' && !matchData.match && <MatchCardSkeleton />}
        {matchData.status === 'error' && !matchData.match && (
          <ErrorState
            title="Live scores are unavailable"
            description={matchData.error}
            onRetry={matchData.retry}
          />
        )}
        {matchData.status === 'empty' && (
          <EmptyState
            title="No matches in the feed"
            description="The match API has not returned any fixtures yet."
          />
        )}
        {liveMatch && (
          <>
            <FeaturedMatch
              match={liveMatch}
              connectionStatus={matchData.connectionStatus}
              syncStatus={matchData.syncStatus}
            />
            <RecentDeliveries balls={matchData.balls} />
          </>
        )}
        {!liveMatch && matchData.status !== 'loading' && matchData.status !== 'empty' && matchData.status !== 'error' && (
          <EmptyState
            title="No match currently live"
            description="Check the match list for completed or scheduled games."
            action={<Link className="button button--quiet" to="/matches">Browse matches</Link>}
          />
        )}
        {matchData.status === 'error' && matchData.match && (
          <p className="inline-notice" role="status">
            Refresh failed. Showing the last received match data.{' '}
            <button type="button" className="text-button" onClick={matchData.retry}>Retry</button>
          </p>
        )}
      </section>

      <section className="home-hero" aria-labelledby="home-title">
        <div className="home-hero__copy">
          <p className="eyebrow"><span className="eyebrow__dot" /> THE MATCH, IN EVERY MOMENT</p>
          <h1 id="home-title">
            Cricket is more than a score.
            <span>Stay for every over.</span>
          </h1>
          <p className="home-hero__description">
            Follow the live game, read the turning points and join the conversation — all from one match centre.
          </p>
          <div className="home-hero__actions">
            <Link className="button button--accent" to={liveMatch
              ? `/matches/${encodeURIComponent(liveMatch.id)}`
              : '/matches'}
            >
              {liveMatch ? 'Follow live match' : 'View match schedule'} <span aria-hidden="true">→</span>
            </Link>
            <Link className="button button--quiet" to="/matches">View all matches</Link>
          </div>
        </div>
        <div className="home-hero__index" aria-hidden="true">01 <span /> 03</div>
      </section>

      {!(matchData.status === 'error' && matchData.matches.length === 0) && (
        <section className="home-match-groups" id="match-schedule" aria-label="Match schedule">
        <MatchGroup
          title="Live matches"
          matches={liveMatches}
          loading={matchData.status === 'loading' && matchData.matches.length === 0}
          emptyTitle="Nothing in play right now"
          emptyDescription="No live fixtures are currently available from the match API."
        />
        <MatchGroup
          title="Coming up"
          matches={upcomingMatches}
          loading={matchData.status === 'loading' && matchData.matches.length === 0}
          emptyTitle="No upcoming fixtures"
          emptyDescription="The current API does not include scheduled fixtures."
        />
        <MatchGroup
          title="Recent results"
          matches={recentResults}
          loading={matchData.status === 'loading' && matchData.matches.length === 0}
          emptyTitle="No results yet"
          emptyDescription="Completed match results will appear here when the API provides them."
        />
        </section>
      )}

      <section className="home-experience" id="fan-zone">
        <div className="home-experience__intro">
          <p className="eyebrow">More than the numbers</p>
          <h2>Every match has more than one story.</h2>
          <p>Open a match centre to explore the features backed by this match's live data.</p>
        </div>
        <div className="experience-links">
          {[
            ['01', 'Key moments', 'Commentary grounded in persisted deliveries', 'commentary'],
            ['02', 'Ask the Match', 'Get answers from the current match state', 'ask'],
            ['03', 'Fan predictions', 'Pick the next over and follow the leaderboard', 'predictions'],
            ['04', 'Match discussion', 'Read and join the match conversation', 'discussion'],
          ].map(([number, title, detail, tab]) => (
            <Link
              className="experience-link"
              key={number}
              to={matchData.match
                ? `/matches/${encodeURIComponent(matchData.match.id)}?tab=${tab}`
                : '/matches'}
            >
              <span className="experience-link__number">{number}</span>
              <span className="experience-link__copy">
                <strong>{title}</strong>
                <span>{detail}</span>
              </span>
              <span className="experience-link__arrow" aria-hidden="true">↗</span>
            </Link>
          ))}
        </div>
      </section>

      <section className="home-status" aria-label="Service status">
        <div>
          <p className="eyebrow">System status</p>
          <h2>Reliable from first ball to last.</h2>
          <p>Connection status reflects the API health check, not match availability.</p>
        </div>
        <HealthStatus status={health.status} error={health.error} onRetry={health.retry} />
      </section>
    </div>
  )
}
