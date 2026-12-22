import { useCallback, useEffect, useMemo, useReducer, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchLeaderboard,
  fetchOpenPrediction,
  fetchPredictionResults,
  submitPrediction,
} from '../../../services/api/matches.js'
import { mergePredictionResults } from '../../live-score/hooks/matchUpdates.js'
import { getOrCreateLocalParticipantId } from './predictionParticipant.js'
import { fanPredictionReducer, initialFanPredictionState } from './fanPredictionState.js'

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

export default function useFanPredictions({
  match,
  connectionStatus,
  predictionEvents,
  enabled,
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
  const [predictedRunBucket, setPredictedRunBucket] = useState('0')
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
    if (!enabled || !participantId) return undefined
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
    enabled,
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
    (prediction.cycleNumber ?? 1) === (match.currentCycle ?? 1)
    &&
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
        predictedRunBucket: Number(predictedRunBucket),
        wicketInOver,
      })
      dispatch({ type: 'submit-success', prediction })
      await loadData()
    } catch (error) {
      dispatch({ type: 'submit-failure', error: getErrorMessage(error) })
      await loadData()
    }
  }

  const retry = () => setRetryCount((count) => count + 1)

  return {
    completed,
    handleSubmit,
    participantError,
    participantId,
    predictionWindow,
    predictedRunBucket,
    retry,
    results,
    setPredictedRunBucket,
    setWicketInOver,
    state,
    submittedPrediction,
    wicketInOver,
  }
}
