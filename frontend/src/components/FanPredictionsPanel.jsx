import { useCallback, useEffect, useMemo, useReducer, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchLeaderboard,
  fetchOpenPrediction,
  fetchPredictionResults,
  submitPrediction,
} from '../api/matches.js'
import { getOrCreateLocalParticipantId } from '../hooks/predictionParticipant.js'
import { mergePredictionResults } from '../hooks/matchUpdates.js'
import { fanPredictionReducer, initialFanPredictionState } from '../hooks/fanPredictionState.js'

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 409) {
      return 'That prediction window has closed or you already submitted. The latest status is being refreshed.'
    }
    if (error.response?.status === 400) return 'Check the prediction values and try again.'
    return 'Predictions are unavailable right now. Please try again.'
  }
  return error instanceof Error ? error.message : 'Predictions are unavailable right now.'
}

export default function FanPredictionsPanel({
  match,
  connectionStatus,
  predictionEvents = [],
}) {
  const [participant] = useState(() => {
    try {
      return {
        id: getOrCreateLocalParticipantId(
          globalThis.localStorage,
          () => globalThis.crypto.randomUUID(),
        ),
        error: null,
      }
    } catch {
      return {
        id: null,
        error: 'Local storage is required to keep this demo participant consistent.',
      }
    }
  })
  const { id: participantId, error: participantError } = participant
  const [state, dispatch] = useReducer(fanPredictionReducer, initialFanPredictionState)
  const [predictedRuns, setPredictedRuns] = useState('0')
  const [wicketInOver, setWicketInOver] = useState(false)
  const [retryCount, setRetryCount] = useState(0)

  const loadData = useCallback(async (signal) => {
    if (!participantId) return
    dispatch({ type: 'load-start' })
    try {
      const [openPrediction, resultPage, leaderboard] = await Promise.all([
        fetchOpenPrediction(match.id, participantId, signal),
        fetchPredictionResults(match.id, participantId, signal),
        fetchMatchLeaderboard(match.id, 20, signal),
      ])
      if (signal?.aborted) return
      dispatch({
        type: 'load-success',
        openPrediction,
        results: resultPage.predictions ?? [],
        leaderboard: leaderboard.entries ?? [],
      })
    } catch (error) {
      if (!signal?.aborted) {
        dispatch({ type: 'load-failure', error: getErrorMessage(error) })
      }
    }
  }, [match.id, participantId])

  useEffect(() => {
    if (!participantId) return undefined
    const controller = new AbortController()
    void loadData(controller.signal)
    const timer = connectionStatus === 'connected'
      ? null
      : setInterval(() => void loadData(controller.signal), 3000)
    return () => {
      controller.abort()
      if (timer) clearInterval(timer)
    }
  }, [
    connectionStatus,
    loadData,
    match.lastDeliverySeq,
    match.status,
    predictionEvents.length,
    retryCount,
    participantId,
  ])

  const liveResults = useMemo(
    () => predictionEvents.filter((prediction) => prediction.participantId === participantId),
    [participantId, predictionEvents],
  )
  const results = useMemo(
    () => mergePredictionResults(state.results, liveResults),
    [liveResults, state.results],
  )
  const predictionWindow = state.openPrediction
  const submittedPrediction = mergePredictionResults(
    predictionWindow?.submittedPrediction ? [predictionWindow.submittedPrediction] : [],
    results,
  ).find((prediction) => (
    prediction.innings === predictionWindow?.innings
    && prediction.overNumber === predictionWindow?.overNumber
  ))
  const completed = match.status !== 'LIVE'

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!participantId || !predictionWindow?.open || submittedPrediction || state.submitting) return
    dispatch({ type: 'submit-start' })
    try {
      const prediction = await submitPrediction(match.id, {
        participantId,
        innings: predictionWindow.innings,
        overNumber: predictionWindow.overNumber,
        predictedRuns: Number(predictedRuns),
        wicketInOver,
      })
      dispatch({ type: 'submit-success', prediction })
      await loadData()
    } catch (error) {
      dispatch({ type: 'submit-failure', error: getErrorMessage(error) })
      await loadData()
    }
  }

  return (
    <section className="fan-predictions-panel" aria-labelledby="fan-predictions-title">
      <div className="ball-history-heading">
        <h4 id="fan-predictions-title">Fan predictions</h4>
        <span>Match points</span>
      </div>
      <p className="fan-predictions-intro">
        Playing as <strong>Local demo participant</strong>
        {participantId && <span> · {participantId.slice(-6)}</span>}
      </p>

      {participantError && <p className="fan-predictions-error" role="alert">{participantError}</p>}
      {state.loading && !predictionWindow && <p className="fan-predictions-state" role="status">Loading prediction window…</p>}
      {state.error && (
        <div className="fan-predictions-error" role="alert">
          <p>{state.error}</p>
          <button type="button" className="retry-button" onClick={() => setRetryCount((count) => count + 1)}>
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

          {submittedPrediction ? (
            <div className="prediction-submitted" role="status">
              <p>
                Your pick: <strong>{submittedPrediction.predictedRuns} runs</strong>,
                {' '}{submittedPrediction.wicketInOver ? 'wicket expected' : 'no wicket expected'}.
              </p>
              <span>{submittedPrediction.resolved
                ? `Result: ${submittedPrediction.actualRuns} runs · ${submittedPrediction.actualWicketInOver ? 'wicket' : 'no wicket'} · ${submittedPrediction.pointsAwarded} points`
                : 'Submitted · result will be settled when the over ends.'}</span>
            </div>
          ) : (
            <form className="prediction-form" onSubmit={handleSubmit}>
              <label>
                Runs in this over
                <input
                  type="number"
                  min="0"
                  max="99"
                  required
                  value={predictedRuns}
                  onChange={(change) => setPredictedRuns(change.target.value)}
                />
              </label>
              <label className="prediction-checkbox">
                <input
                  type="checkbox"
                  checked={wicketInOver}
                  onChange={(change) => setWicketInOver(change.target.checked)}
                />
                A wicket will fall
              </label>
              <button type="submit" disabled={state.submitting || participantError}>
              {state.submitting ? 'Submitting…' : 'Lock prediction'}
              </button>
            </form>
          )}
        </div>
      )}

      {!state.loading && (!predictionWindow?.open || completed) && (
        <p className="fan-predictions-state" role="status">
          {completed
            ? match.status === 'ARCHIVED'
              ? 'This demo match is archived. No new predictions can be submitted.'
              : 'The match is complete. No new predictions can be submitted.'
            : predictionWindow?.message ?? 'There is no open prediction window.'}
        </p>
      )}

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
                  <strong>Innings {prediction.innings} · Over {prediction.overNumber + 1}</strong>
                  <span>{prediction.predictedRuns} runs · {prediction.wicketInOver ? 'wicket' : 'no wicket'}</span>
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
