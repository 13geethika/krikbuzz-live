import CommentaryPanel from './CommentaryPanel.jsx'
import AskMatchPanel from './AskMatchPanel.jsx'
import FanPredictionsPanel from './FanPredictionsPanel.jsx'
import MatchDiscussionPanel from './MatchDiscussionPanel.jsx'

function describeDelivery(ball) {
  if (ball.wicket) {
    return `Wicket${ball.wicketType ? ` · ${ball.wicketType.toLowerCase()}` : ''}`
  }
  if (ball.extraType === 'WIDE') return `Wide · ${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
  if (ball.extraType === 'NO_BALL') return `No-ball · ${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
  if (ball.extraType === 'BYE') return `Bye · ${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
  if (ball.extraType === 'LEG_BYE') return `Leg-bye · ${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
  if (ball.runs === 0) return 'Dot ball'
  return `${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
}
function EmptyHistory() {
  return <p className="ball-history-empty">The first delivery is yet to be bowled.</p>
}

export default function MatchCenter({
  status,
  connectionStatus,
  match,
  balls,
  commentary = [],
  commentaryStatus = 'loading',
  predictionEvents = [],
  discussionEvents = [],
  error,
  onRetry,
}) {
  const battingTeam = match
    ? match.currentInnings % 2 === 1 ? match.team1 : match.team2
    : null
  const recentBalls = [...balls].reverse()

  return (
    <section className="match-center-section section-wrap" id="match-center" aria-labelledby="match-center-title">
      <div className="section-kicker">
        <span>01 — Live match centre</span>
        <span>Match data from the Krikbuzz API</span>
      </div>
      <div className="match-center-heading">
        <div>
          <p className="eyebrow">On the field</p>
          <h2 id="match-center-title">The demo match.</h2>
        </div>
        <span
          className={`polling-note polling-note--${connectionStatus}`}
          role="status"
          aria-live="polite"
        >
          <span aria-hidden="true" />
          {connectionStatus === 'connected'
            ? 'Live updates connected'
            : connectionStatus === 'reconnecting'
              ? 'Reconnecting · REST fallback active'
              : 'Connecting · REST fallback active'}
        </span>
      </div>

      {status === 'loading' && (
        <div className="match-state-card" role="status">
          <span className="match-state-indicator match-state-indicator--loading" />
          <div>
            <h3>Loading match data</h3>
            <p>Connecting to the match API…</p>
          </div>
        </div>
      )}

      {status === 'empty' && (
        <div className="match-state-card" role="status">
          <span className="match-state-indicator" />
          <div>
            <h3>No matches available</h3>
            <p>The API has not returned a match yet. Check back shortly.</p>
          </div>
          <button className="retry-button" type="button" onClick={onRetry}>Try again ↻</button>
        </div>
      )}

      {status === 'error' && !match && (
        <div className="match-state-card match-state-card--error" role="alert">
          <span className="match-state-indicator match-state-indicator--error" />
          <div>
            <h3>Match data is unavailable</h3>
            <p>{error}</p>
          </div>
          <button className="retry-button" type="button" onClick={onRetry}>Try again ↻</button>
        </div>
      )}

      {status === 'error' && match && (
        <p className="match-refresh-error" role="status">
          Refresh failed: {error} Showing the last received score.
          <button className="retry-button" type="button" onClick={onRetry}>Retry</button>
        </p>
      )}

      {match && (
        <article className="match-card">
          <div className="match-card-topline">
            <span className={`live-indicator ${match.status !== 'LIVE' ? 'live-indicator--completed' : ''}`}>
              <span /> {match.status}
            </span>
            <span className="match-innings">INNINGS {match.currentInnings}</span>
          </div>
          <h3 className="match-name">{match.matchName}</h3>
          <div className="match-score-layout">
            <div className="match-team-list">
              <p className={battingTeam === match.team1 ? 'match-team match-team--batting' : 'match-team'}>
                <span className="team-initial">{match.team1.slice(0, 1)}</span>
                <span>{match.team1}</span>
                {battingTeam === match.team1 && <span className="batting-label">Batting</span>}
              </p>
              <p className={battingTeam === match.team2 ? 'match-team match-team--batting' : 'match-team'}>
                <span className="team-initial">{match.team2.slice(0, 1)}</span>
                <span>{match.team2}</span>
                {battingTeam === match.team2 && <span className="batting-label">Batting</span>}
              </p>
            </div>
            <div className="score-divider" />
            <div className="match-score">
              <p className="score-label">{battingTeam} · Innings {match.currentInnings}</p>
              <p className="score-value">{match.totalRuns}<span>/{match.wickets}</span></p>
              <p className="score-overs">
                {match.status === 'ARCHIVED' && match.legalBalls > match.oversLimit * 6
                  ? `Legacy record · ${match.overs} overs recorded (format: ${match.oversLimit})`
                  : `${match.overs} / ${match.oversLimit} overs`}
              </p>
              {match.targetRuns && match.status !== 'COMPLETED' && (
                <p className="score-overs">Target {match.targetRuns}</p>
              )}
            </div>
          </div>
          {match.result && <p className="match-result">{match.result}</p>}
          {match.innings?.filter((innings) => innings.completed).map((innings) => (
            <p className="completed-innings" key={innings.innings}>
              Innings {innings.innings} · {innings.battingTeam}: {innings.runs}/{innings.wickets}
              {' '}({innings.overs} overs)
            </p>
          ))}
          <div className="match-stat-grid">
            <div><span>Overs</span><strong>{match.overs}</strong></div>
            <div><span>Run rate</span><strong>{Number(match.runRate).toFixed(2)}</strong></div>
            <div><span>Legal balls</span><strong>{match.legalBalls}</strong></div>
          </div>
          <div className="ball-history">
            <div className="ball-history-heading">
              <h4>Recent deliveries</h4>
              <span>{balls.length ? `Latest ${balls.length}` : 'Waiting for first ball'}</span>
            </div>
            {recentBalls.length === 0 ? <EmptyHistory /> : (
              <ol className="ball-list" aria-label="Recent ball history">
                {recentBalls.map((ball) => (
                  <li className={ball.wicket ? 'ball-row ball-row--wicket' : 'ball-row'} key={`${ball.innings}-${ball.seq}`}>
                    <span className="ball-over">{ball.overNumber}.{ball.ballNumber}</span>
                    <span className="ball-event">{describeDelivery(ball)}</span>
                    <span className="ball-total">{ball.totalRuns}</span>
                  </li>
                ))}
              </ol>
            )}
          </div>
          <CommentaryPanel
            status={commentaryStatus}
            entries={commentary}
            onRetry={onRetry}
          />
          <FanPredictionsPanel
            match={match}
            connectionStatus={connectionStatus}
            predictionEvents={predictionEvents}
          />
          <AskMatchPanel key={match.id} matchId={match.id} />
          <MatchDiscussionPanel
            key={match.id}
            matchId={match.id}
            connectionStatus={connectionStatus}
            discussionEvents={discussionEvents}
          />
        </article>
      )}
    </section>
  )
}
