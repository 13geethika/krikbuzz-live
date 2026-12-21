import { useCallback, useEffect, useRef, useState } from 'react'
import axios from 'axios'
import { fetchMatchBalls, fetchMatches } from '../api/matches.js'

const POLL_INTERVAL_MS = 3000
const DISPLAYED_BALLS = 8
const DEMO_MATCH_ID = 'demo'

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response) {
      return `The match API returned HTTP ${error.response.status}.`
    }

    if (error.code === 'ECONNABORTED') {
      return 'The match API did not respond within 5 seconds.'
    }

    return 'Could not load match data. Check that the backend is running.'
  }

  return error instanceof Error ? error.message : 'An unexpected match API error occurred.'
}

export default function useMatchData() {
  const [state, setState] = useState({
    status: 'loading',
    matches: [],
    match: null,
    balls: [],
    error: null,
  })
  const [retryCount, setRetryCount] = useState(0)
  const matchIdRef = useRef(null)
  const lastSequenceRef = useRef(0)
  const ballsRef = useRef([])

  const refresh = useCallback(async (signal) => {
    try {
      const matches = await fetchMatches(signal)
      if (signal.aborted) return

      const match = matches.find((item) => item.id === DEMO_MATCH_ID) ?? matches[0] ?? null
      if (!match) {
        matchIdRef.current = null
        lastSequenceRef.current = 0
        ballsRef.current = []
        setState({ status: 'empty', matches, match: null, balls: [], error: null })
        return
      }

      if (matchIdRef.current !== match.id) {
        matchIdRef.current = match.id
        lastSequenceRef.current = 0
        ballsRef.current = []
      }

      const history = await fetchMatchBalls(match.id, lastSequenceRef.current, signal)
      if (signal.aborted) return

      const addedBalls = history.balls ?? []
      if (addedBalls.length > 0) {
        lastSequenceRef.current = Math.max(
          lastSequenceRef.current,
          ...addedBalls.map((ball) => ball.seq),
        )
        ballsRef.current = [...ballsRef.current, ...addedBalls].slice(-50)
      }

      setState({
        status: 'ready',
        matches,
        match,
        balls: ballsRef.current.slice(-DISPLAYED_BALLS),
        error: null,
      })
    } catch (error) {
      if (signal.aborted) return
      setState((current) => ({
        ...current,
        status: 'error',
        error: getErrorMessage(error),
      }))
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    let timerId
    let stopped = false

    const poll = async () => {
      await refresh(controller.signal)
      if (!stopped) {
        timerId = setTimeout(poll, POLL_INTERVAL_MS)
      }
    }

    void poll()
    return () => {
      stopped = true
      controller.abort()
      clearTimeout(timerId)
    }
  }, [refresh, retryCount])

  const retry = useCallback(() => {
    setState((current) => ({
      ...current,
      status: current.match ? 'ready' : 'loading',
      error: null,
    }))
    setRetryCount((count) => count + 1)
  }, [])

  return { ...state, retry }
}
