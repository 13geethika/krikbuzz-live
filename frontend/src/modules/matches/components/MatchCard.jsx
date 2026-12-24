import { Link } from 'react-router-dom'
import Card from '../../../components/ui/Card.jsx'
import MatchStatus from '../../../components/ui/MatchStatus.jsx'
import TeamBadge from '../../../components/ui/TeamBadge.jsx'
import { formatRunRate } from '../../../utils/score.js'

export default function MatchCard({ match }) {
  const historicalOvers = Number(match.legalBalls) > Number(match.oversLimit) * 6
  const isUpcoming = ['UPCOMING', 'SCHEDULED', 'FIXTURE'].includes(match.status)
  return (
    <Card as="article" className="match-list-card">
      <div className="match-list-card__topline">
        <MatchStatus status={match.status} />
        <span className="match-list-card__format">
          {historicalOvers
            ? `Historical record · ${match.overs ?? '—'} overs`
            : `Limited overs · ${match.oversLimit ?? '—'} overs`}
        </span>
      </div>
      <p className="match-list-card__name">{match.matchName || 'Cricket match'}</p>
      <div className="match-list-card__teams">
        {[match.team1, match.team2].map((team, index) => (
          <div className="match-list-card__team" key={`${team}-${index}`}>
            <TeamBadge name={team} tone={index === 0 ? 'home' : 'away'} />
            <span className="match-list-card__team-name">{team || 'Team name unavailable'}</span>
          </div>
        ))}
      </div>
      <div className="match-list-card__score">
        {isUpcoming ? (
          <span>Yet to start · {match.oversLimit ?? 20}-over fixture</span>
        ) : (
          <>
            <strong>{match.totalRuns ?? '—'}/{match.wickets ?? '—'}</strong>
            <span>{match.overs ?? '—'} overs</span>
            {match.status === 'LIVE' && <span>CRR {formatRunRate(match.runRate)}</span>}
          </>
        )}
        {match.result && <span className="match-list-card__result">{match.result}</span>}
      </div>
      <Link
        className="match-list-card__link"
        to={`/matches/${encodeURIComponent(match.id)}`}
        aria-label={`Open ${match.matchName || 'match'} match centre`}
      >
        Open match centre <span aria-hidden="true">→</span>
      </Link>
    </Card>
  )
}
