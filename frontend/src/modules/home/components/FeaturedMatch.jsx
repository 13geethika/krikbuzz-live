import { Link } from 'react-router-dom'
import Badge from '../../../components/ui/Badge.jsx'
import MatchStatus from '../../../components/ui/MatchStatus.jsx'
import TeamBadge from '../../../components/ui/TeamBadge.jsx'
import { formatRunRate } from '../../../utils/score.js'

export default function FeaturedMatch({ match, connectionStatus, syncStatus = 'live' }) {
  return (
    <article className="featured-match" aria-labelledby="featured-match-title">
      <div className="featured-match__header">
        <div className="featured-match__labels">
          <Badge tone={match.status === 'LIVE' ? 'live' : 'neutral'}>
            {match.id === 'demo' ? 'Demo match' : 'Featured match'}
          </Badge>
          <MatchStatus status={match.status} />
        </div>
        <span className={`connection-indicator connection-indicator--${syncStatus === 'catching-up'
          ? 'catching-up'
          : connectionStatus}`}>
          <span aria-hidden="true" />
          {syncStatus === 'catching-up'
            ? 'Catching up'
            : connectionStatus === 'connected'
              ? 'Live data'
            : connectionStatus === 'reconnecting'
              ? 'Reconnecting'
              : 'Connecting'}
        </span>
      </div>

      <h2 id="featured-match-title">{match.matchName || 'Match centre'}</h2>

      <div className="featured-match__scoreline">
        <div className="featured-match__team">
          <TeamBadge name={match.team1} tone="home" size="large" />
          <span>{match.team1 || 'Team 1'}</span>
        </div>
        <div className="featured-match__score">
          <span className="featured-match__innings">
            CYCLE {match.currentCycle ?? 1} · INNINGS {match.currentInnings}
          </span>
          <strong>{match.totalRuns ?? '—'}<span>/{match.wickets ?? '—'}</span></strong>
          <span>{match.overs ?? '—'} overs</span>
        </div>
        <div className="featured-match__team featured-match__team--away">
          <TeamBadge name={match.team2} tone="away" size="large" />
          <span>{match.team2 || 'Team 2'}</span>
        </div>
      </div>

      <div className="featured-match__footer">
        <span>
          CRR <strong>{formatRunRate(match.runRate)}</strong>
          {match.targetRuns && match.status === 'LIVE' && (
            <> <span className="featured-match__separator">/</span> Target <strong>{match.targetRuns}</strong></>
          )}
        </span>
        <Link className="button button--accent" to={`/matches/${encodeURIComponent(match.id)}`}>
          Open match centre <span aria-hidden="true">→</span>
        </Link>
      </div>
    </article>
  )
}
