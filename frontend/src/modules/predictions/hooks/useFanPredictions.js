import { useCallback, useEffect, useMemo, useReducer, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchLeaderboard,
  fetchOpenPrediction,
  fetchPredictionResults,
  submitPrediction,
} from '../../../services/api/matches.js'
import useAuth from '../../auth/hooks/useAuth.js'
import { validateRunBucket } from '../../../utils/validation.js'
import { mergePredictionResults } from '../../live-score/hooks/matchUpdates.js'
import { fanPredictionReducer, initialFanPredictionState } from './fanPredictionState.js'

const BUCKET_LABELS = ['0-5', '6-10', '11+']

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 401) return 'Please sign in to lock your prediction.'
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
  const { user, isAuthenticated } = useAuth()
  const participantId = user?.participantId ?? null
  const [state, dispatch] = useReducer(fanPredictionReducer, initialFanPredictionState)
  const [predictedRunBucket, setPredictedRunBucket] = useState('0')
  const [wicketInOver, setWicketInOver] = useState(false)
  const [retryCount, setRetryCount] = useState(0)

  const loadData = useCallback(async (signal) => {
    dispatch({ type: 'load-start' })
    try {
      const [openPrediction, leaderboard, resultPage] = await Promise.all([
        fetchOpenPrediction(match.id, signal),
        fetchMatchLeaderboard(match.id, 20, signal),
        isAuthenticated ? fetchPredictionResults(match.id, signal) : Promise.resolve({ predictions: [] }),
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
  }, [isAuthenticated, match.id])

  useEffect(() => {
    if (!enabled) return undefined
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
    () => (participantId
      ? predictionEvents.filter((prediction) => prediction.participantId === participantId)
      : []),
    [participantId, predictionEvents],
  )
  const results = useMemo(
    () => mergePredictionResults(state.results, liveResults),
    [liveResults, state.results],
  )
  const predictionWindow = state.openPrediction
  const submittedPrediction = isAuthenticated
    ? mergePredictionResults(
      predictionWindow?.submittedPrediction ? [predictionWindow.submittedPrediction] : [],
      results,
    ).find((prediction) => (
      (prediction.cycleNumber ?? 1) === (match.currentCycle ?? 1)
      && prediction.innings === predictionWindow?.innings
      && prediction.overNumber === predictionWindow?.overNumber
    ))
    : null
  const completed = match.status !== 'LIVE'

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!isAuthenticated || !predictionWindow?.open || submittedPrediction || state.submitting) return
    const bucketError = validateRunBucket(predictedRunBucket)
    if (bucketError) {
      dispatch({ type: 'submit-failure', error: bucketError })
      return
    }
    dispatch({ type: 'submit-start' })
    try {
      const bucketIndex = Number(predictedRunBucket)
      const prediction = await submitPrediction(match.id, {
        innings: predictionWindow.innings,
        over: predictionWindow.overNumber,
        bucket: BUCKET_LABELS[bucketIndex] ?? '0-5',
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
  }
}
