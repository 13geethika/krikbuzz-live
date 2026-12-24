import { Link, useLocation } from 'react-router-dom'
import useFanPredictions from '../hooks/useFanPredictions.js'

export default function FanPredictionsPanel({
  match,
  connectionStatus,
  predictionEvents = [],
  enabled = true,
}) {
  const location = useLocation()
  const fromPath = `${location.pathname}${location.search}`
  const {
    completed,
    handleSubmit,
    isAuthenticated,
    participantId,
    predictionWindow,
    predictedRunBucket,
    retry,
    results,
    setPredictedRunBucket,
    setWicketInOver,
    state,
    submittedPrediction,
    user,
    wicketInOver,
  } = useFanPredictions({ match, connectionStatus, predictionEvents, enabled })
  const runBucketLabel = (bucket) => ['0–5 runs', '6–10 runs', '11+ runs'][bucket] ?? 'Unknown bucket'
  const showSignedIn = typeof isAuthenticated === 'boolean' ? isAuthenticated : Boolean(participantId)

  return (
    <section className="fan-predictions-panel" aria-labelledby="fan-predictions-title">
      <div className="ball-history-heading">
        <h4 id="fan-predictions-title">Fan predictions</h4>
        <span>Match points</span>
      </div>
      <p className="fan-predictions-intro">
        {user?.name ? (
          <>Playing as <strong>{user.name}</strong></>
        ) : participantId ? (
          <>
            Playing as <strong>Local demo participant</strong>
            <span> · {participantId.slice(-6)}</span>
          </>
        ) : (
          'Sign in to submit over predictions and appear on the leaderboard.'
        )}
      </p>

      {state.loading && !predictionWindow && <p className="fan-predictions-state" role="status">Loading prediction window…</p>}
      {state.error && (
        <div className="fan-predictions-error" role="alert">
          <p>{state.error}</p>
          <button type="button" className="retry-button" onClick={retry}>
            Retry
          </button>
        </div>
      )}
      {state.submitError && <p className="fan-predictions-error" role="alert">{state.submitError}</p>}

      {predictionWindow?.open && !completed && (
        <div className="prediction-window">
          <div className="prediction-window-heading">
            <div>
              <span className="prediction-kicker">UP NEXT</span>
              <strong>Innings {predictionWindow.innings} · Over {predictionWindow.overNumber + 1}</strong>
            </div>
            <span className="prediction-window-legal-balls">
              {predictionWindow.legalBalls} legal balls so far
            </span>
          </div>
          <p className="prediction-close-condition">{predictionWindow.closeCondition}</p>

          {!showSignedIn ? (
            <div className="auth-callout">
              <span>Sign in to lock your prediction for this over.</span>
              <div className="auth-callout__actions">
                <Link className="button button--quiet" to="/login" state={{ from: fromPath }}>Sign in</Link>
                <Link className="button button--accent" to="/signup" state={{ from: fromPath }}>Create account</Link>
              </div>
            </div>
          ) : submittedPrediction ? (
            <div className="prediction-submitted" role="status">
              <p>
                Your pick: <strong>{runBucketLabel(submittedPrediction.predictedRunBucket)}</strong>,
                {' '}{submittedPrediction.wicketInOver ? 'wicket expected' : 'no wicket expected'}.
              </p>
              <span>{submittedPrediction.resolved
                ? `Result: ${submittedPrediction.actualRuns} runs (${runBucketLabel(submittedPrediction.actualRunBucket)}) · ${submittedPrediction.actualWicketInOver ? 'wicket' : 'no wicket'} · ${submittedPrediction.pointsAwarded} points`
                : 'Submitted · result will be settled when the over ends.'}</span>
            </div>
          ) : (
            <form className="prediction-form" onSubmit={handleSubmit}>
              <label>
                Runs bucket
                <select
                  value={predictedRunBucket}
                  onChange={(change) => setPredictedRunBucket(change.target.value)}
                >
                  <option value="0">0–5 runs</option>
                  <option value="1">6–10 runs</option>
                  <option value="2">11+ runs</option>
                </select>
              </label>
              <label className="prediction-checkbox">
                <input
                  type="checkbox"
                  checked={wicketInOver}
                  onChange={(change) => setWicketInOver(change.target.checked)}
                />
                A wicket will fall
              </label>
              <button type="submit" disabled={state.submitting}>
                {state.submitting ? 'Submitting…' : 'Lock prediction'}
              </button>
            </form>
          )}
          <p className="prediction-scoring-note">
            Scoring: 10 points for the correct bucket, 3 for an adjacent bucket, otherwise 0.
            Wicket picks are used as leaderboard tie-breakers, not awarded points.
          </p>
        </div>
      )}

      {!state.loading && (!predictionWindow?.open || completed) && (
        <p className="fan-predictions-state" role="status">
          {completed
            ? match.status === 'ARCHIVED'
              ? 'This demo match is archived. No new predictions can be submitted.'
              : ['UPCOMING', 'SCHEDULED', 'FIXTURE'].includes(match.status)
                ? 'Predictions open when the match starts.'
                : 'The match is complete. No new predictions can be submitted.'
            : predictionWindow?.message ?? 'There is no open prediction window.'}
        </p>
      )}

      {showSignedIn && (
        <div className="prediction-results">
          <div className="ball-history-heading">
            <h5>Your predictions</h5>
            <span>{results.length ? `${results.length} submitted` : 'None yet'}</span>
          </div>
          {results.length === 0 ? (
            <p className="fan-predictions-state">Your submitted predictions and results will appear here.</p>
          ) : (
            <ol className="prediction-result-list">
              {results.map((prediction) => (
                <li key={prediction.id}>
                  <div>
                    <strong>Cycle {prediction.cycleNumber ?? 1} · Innings {prediction.innings} · Over {prediction.overNumber + 1}</strong>
                    <span>{runBucketLabel(prediction.predictedRunBucket)} · {prediction.wicketInOver ? 'wicket' : 'no wicket'}</span>
                  </div>
                  <span className="prediction-points">
                    {prediction.resolved
                      ? `${prediction.pointsAwarded} pts`
                      : 'Pending'}
                  </span>
                </li>
              ))}
            </ol>
          )}
        </div>
      )}

      <div className="prediction-leaderboard">
        <div className="ball-history-heading">
          <h5>Leaderboard</h5>
          <span>{state.leaderboard.length ? 'This match' : 'Awaiting results'}</span>
        </div>
        {state.leaderboard.length === 0 ? (
          <p className="fan-predictions-state">No points have been awarded yet.</p>
        ) : (
          <ol className="prediction-leaderboard-list">
            {state.leaderboard.map((entry) => (
              <li key={entry.participantId}>
                <span className="prediction-rank">{entry.rank}</span>
                <span className="prediction-leader-name">{entry.participantName}</span>
                <strong>{entry.points} pts</strong>
              </li>
            ))}
          </ol>
        )}
      </div>
    </section>
  )
}
