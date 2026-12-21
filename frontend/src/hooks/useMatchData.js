import { useCallback, useEffect, useRef, useState } from 'react'
import axios from 'axios'
import { connectToMatchUpdates, fetchMatchBalls, fetchMatches } from '../api/matches.js'
import { appendRecentBall, applyMatchUpdate } from './matchUpdates.js'

const POLL_INTERVAL_MS = 3000
const DISPLAYED_BALLS = 8
const HISTORY_PAGE_SIZE = 20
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
    connectionStatus: 'connecting',
    matches: [],
    match: null,
    balls: [],
    error: null,
  })
  const [retryCount, setRetryCount] = useState(0)
  const matchIdRef = useRef(null)
  const matchRef = useRef(null)
  const lastSequenceRef = useRef(0)
  const ballsRef = useRef([])
  const refreshPromiseRef = useRef(null)
  const connectionStatusRef = useRef('connecting')
  const recoveryPendingRef = useRef(false)

  const setConnectionStatus = useCallback((connectionStatus) => {
    connectionStatusRef.current = connectionStatus
    setState((current) => ({ ...current, connectionStatus }))
  }, [])

  const refresh = useCallback((signal) => {
    if (refreshPromiseRef.current) {
      return refreshPromiseRef.current
    }

    const request = (async () => {
      try {
        const matches = await fetchMatches(signal)
        if (signal.aborted) return

        let match = matches.find((item) => item.id === DEMO_MATCH_ID) ?? matches[0] ?? null
        if (!match) {
          matchIdRef.current = null
          matchRef.current = null
          lastSequenceRef.current = 0
          ballsRef.current = []
          setState({
            status: 'empty',
            connectionStatus: connectionStatusRef.current,
            matches,
            match: null,
            balls: [],
            error: null,
          })
          return
        }

        if (matchIdRef.current !== match.id) {
          matchIdRef.current = match.id
          lastSequenceRef.current = Math.max(0, match.lastDeliverySeq - DISPLAYED_BALLS)
          ballsRef.current = []
        }

        let hasMore = true
        while (hasMore && !signal.aborted) {
          const history = await fetchMatchBalls(
            match.id,
            lastSequenceRef.current,
            HISTORY_PAGE_SIZE,
            signal,
          )
          for (const ball of history.balls ?? []) {
            ballsRef.current = appendRecentBall(ballsRef.current, ball)
          }
          lastSequenceRef.current = Math.max(lastSequenceRef.current, history.nextCursor ?? 0)
          hasMore = Boolean(history.hasMore)
        }
        if (signal.aborted) return

        const previousMatch = matchRef.current
        if (previousMatch?.id === match.id && previousMatch.lastDeliverySeq > match.lastDeliverySeq) {
          match = previousMatch
        }
        recoveryPendingRef.current = lastSequenceRef.current < match.lastDeliverySeq
        matchRef.current = match
        const currentMatches = matches.map((item) => item.id === match.id ? match : item)
        setState({
          status: 'ready',
          connectionStatus: connectionStatusRef.current,
          matches: currentMatches,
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
    })()

    refreshPromiseRef.current = request
    void request.finally(() => {
      if (refreshPromiseRef.current === request) {
        refreshPromiseRef.current = null
      }
    })
    return request
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    let stopped = false
    let socket = null
    let reconnectTimer
    let retryDelay = 1000

    const scheduleReconnect = () => {
      if (stopped || reconnectTimer) return
      setConnectionStatus('reconnecting')
      reconnectTimer = setTimeout(() => {
        reconnectTimer = null
        openSocket()
      }, retryDelay)
      retryDelay = Math.min(retryDelay * 2, 30000)
    }

    const receiveEvent = async (event) => {
      if (event.matchId !== matchIdRef.current) return
      if (event.type === 'DELIVERY') {
        if (event.seq <= lastSequenceRef.current) return
        if (event.seq > lastSequenceRef.current + 1) {
          recoveryPendingRef.current = true
          await refresh(controller.signal)
          if (event.seq > lastSequenceRef.current + 1) return
          if (event.seq <= lastSequenceRef.current) return
        }
        lastSequenceRef.current = event.seq
      } else if (event.type !== 'INNINGS_COMPLETED' && event.type !== 'MATCH_COMPLETED') {
        return
      }

      const update = applyMatchUpdate(matchRef.current, ballsRef.current, event)
      matchRef.current = update.match
      ballsRef.current = update.balls.slice(-50)
      setState((current) => {
        const matches = current.matches.map((item) =>
          item.id === update.match?.id ? update.match : item,
        )
        return {
          ...current,
          status: 'ready',
          match: update.match,
          matches,
          balls: update.balls.slice(-DISPLAYED_BALLS),
          error: null,
        }
      })

      if (event.type === 'INNINGS_COMPLETED' || event.type === 'MATCH_COMPLETED') {
        void refresh(controller.signal)
      }
    }

    const openSocket = () => {
      if (stopped || socket || !matchIdRef.current) return
      setConnectionStatus(retryDelay === 1000 ? 'connecting' : 'reconnecting')
      try {
        socket = connectToMatchUpdates(matchIdRef.current)
      } catch {
        scheduleReconnect()
        return
      }

      socket.onopen = () => {
        retryDelay = 1000
        recoveryPendingRef.current = true
        setConnectionStatus('connected')
        void refresh(controller.signal)
      }
      socket.onmessage = (message) => {
        try {
          void receiveEvent(JSON.parse(message.data)).catch((error) => {
            setState((current) => ({
              ...current,
              error: getErrorMessage(error),
            }))
          })
        } catch {
          setState((current) => ({
            ...current,
            error: 'Received an invalid live match update.',
          }))
        }
      }
      socket.onerror = () => socket?.close()
      socket.onclose = () => {
        socket = null
        scheduleReconnect()
      }
    }

    const fallbackPoll = async () => {
      if (connectionStatusRef.current === 'connected' && !recoveryPendingRef.current) return
      await refresh(controller.signal)
      if (!socket && !reconnectTimer && matchIdRef.current) {
        openSocket()
      }
    }

    void refresh(controller.signal).then(openSocket)
    const pollTimer = setInterval(() => {
      void fallbackPoll()
    }, POLL_INTERVAL_MS)

    return () => {
      stopped = true
      controller.abort()
      clearInterval(pollTimer)
      clearTimeout(reconnectTimer)
      socket?.close()
    }
  }, [refresh, retryCount, setConnectionStatus])

  const retry = useCallback(() => {
    connectionStatusRef.current = 'connecting'
    setState((current) => ({
      ...current,
      status: current.match ? 'ready' : 'loading',
      connectionStatus: 'connecting',
      error: null,
    }))
    setRetryCount((count) => count + 1)
  }, [])

  return { ...state, retry }
}
