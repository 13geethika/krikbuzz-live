import Badge from '../../../components/ui/Badge.jsx'
import MatchStatus from '../../../components/ui/MatchStatus.jsx'
import TeamBadge from '../../../components/ui/TeamBadge.jsx'
import { getRequiredRunRate, formatRunRate } from '../../../utils/score.js'
import ConnectionStatus from './ConnectionStatus.jsx'

export default function Scoreboard({ match, connectionStatus, syncStatus = 'live' }) {
  const requiredRunRate = getRequiredRunRate(match)
  const recordedOversExceedLimit = Number(match.legalBalls) > Number(match.oversLimit) * 6

  return (
    <section className={`scoreboard${match.status === 'LIVE' ? ' scoreboard--live' : ''}`} aria-labelledby="scoreboard-title">
      <div className="scoreboard__top">
        <div>
          <div className="scoreboard__status-row">
            <MatchStatus status={match.status} />
            {match.status === 'LIVE' && <Badge tone="neutral">Limited overs · {match.oversLimit} overs</Badge>}
          </div>
          <h1 id="scoreboard-title">{match.matchName || `${match.team1 || 'Team 1'} vs ${match.team2 || 'Team 2'}`}</h1>
        </div>
        {match.status === 'LIVE' && (
          <ConnectionStatus status={syncStatus === 'catching-up' ? syncStatus : connectionStatus} />
        )}
      </div>

      <div className="scoreboard__main">
        <div className="scoreboard__teams">
          <div className="scoreboard__team">
            <TeamBadge name={match.team1} tone="home" size="large" />
            <span>{match.team1 || 'Team 1'}</span>
          </div>
          <div className="scoreboard__versus" aria-hidden="true">VS</div>
          <div className="scoreboard__team">
            <TeamBadge name={match.team2} tone="away" size="large" />
            <span>{match.team2 || 'Team 2'}</span>
          </div>
        </div>

        <div className="scoreboard__score">
          <span className="scoreboard__innings">
            CYCLE {match.currentCycle ?? 1} · INNINGS {match.currentInnings || '—'}
          </span>
          <strong aria-live="polite" aria-atomic="true">
            {match.totalRuns ?? '—'}<span>/{match.wickets ?? '—'}</span>
          </strong>
          <span className="scoreboard__overs">
            {match.overs ?? '0.0'} overs
            {match.oversLimit
              ? recordedOversExceedLimit
                ? ` recorded · ${match.oversLimit} over configured limit`
                : ` · ${match.oversLimit} over limit`
              : ''}
          </span>
        </div>
      </div>

      <div className="scoreboard__metrics">
        <div><span>Current run rate</span><strong>{formatRunRate(match.runRate)}</strong></div>
        {match.status === 'LIVE' && match.targetRuns != null && (
          <>
            <div><span>Target</span><strong>{match.targetRuns}</strong></div>
            <div><span>Required run rate</span><strong>{requiredRunRate == null ? '—' : formatRunRate(requiredRunRate)}</strong></div>
          </>
        )}
      </div>

      {match.result && <p className="scoreboard__result">{match.result}</p>}
    </section>
  )
}
