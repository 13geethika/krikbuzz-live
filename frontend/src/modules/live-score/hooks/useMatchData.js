import { useCallback, useEffect, useRef, useState } from 'react'
import axios from 'axios'
import { connectToMatchUpdates } from '../../../services/websocket/matchSocket.js'
import {
  fetchMatchBalls,
  fetchMatchCommentary,
  fetchMatches,
} from '../../../services/api/matches.js'
import {
  MatchUpdateBuffer,
  mergeCommentary,
  mergeDiscussionMessages,
  mergePredictionResults,
} from './matchUpdates.js'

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

function isRecoveryRequired(sync) {
  return sync.needsRecovery
    || sync.awaitingDelivery
    || (sync.match && sync.cursor !== sync.match.lastDeliverySeq)
}

export default function useMatchData(requestedMatchId = null) {
  const [state, setState] = useState({
    status: 'loading',
    connectionStatus: 'connecting',
    matches: [],
    match: null,
    balls: [],
    commentary: [],
    commentaryStatus: 'loading',
    syncStatus: 'loading',
    predictionEvents: [],
    discussionEvents: [],
    error: null,
  })
  const [retryCount, setRetryCount] = useState(0)
  const syncRef = useRef(new MatchUpdateBuffer())
  const matchIdRef = useRef(null)
  const refreshPromiseRef = useRef(null)
  const refreshMatchIdRef = useRef(null)
  const reconcilePromiseRef = useRef(null)
  const commentaryPromiseRef = useRef(null)
  const commentaryRef = useRef([])
  const connectionStatusRef = useRef('connecting')
  const recoveryPendingRef = useRef(false)

  const setConnectionStatus = useCallback((connectionStatus) => {
    connectionStatusRef.current = connectionStatus
    setState((current) => ({
      ...current,
      connectionStatus,
      syncStatus: connectionStatus === 'connected' ? current.syncStatus : 'reconnecting',
    }))
  }, [])

  const publishSyncState = useCallback((matches, error = null) => {
    const snapshot = syncRef.current.getSnapshot()
    setState((current) => {
      const currentMatches = matches ?? current.matches
      return {
        ...current,
        status: snapshot.match ? 'ready' : current.status,
        syncStatus: recoveryPendingRef.current ? 'catching-up' : 'live',
        connectionStatus: connectionStatusRef.current,
        matches: currentMatches.map((item) =>
          item.id === snapshot.match?.id ? snapshot.match : item,
        ),
        match: snapshot.match,
        balls: snapshot.balls.slice(-DISPLAYED_BALLS),
        error,
      }
    })
  }, [])

  const loadCommentary = useCallback((signal, matchId = matchIdRef.current) => {
    if (!matchId) return Promise.resolve()
    if (commentaryPromiseRef.current) return commentaryPromiseRef.current

    const request = fetchMatchCommentary(matchId, 20, signal)
      .then((entries) => {
        if (signal.aborted || matchIdRef.current !== matchId) return
        commentaryRef.current = mergeCommentary(commentaryRef.current, entries)
        setState((current) => ({
          ...current,
          commentary: commentaryRef.current,
          commentaryStatus: 'ready',
        }))
      })
      .catch(() => {
        if (!signal.aborted && matchIdRef.current === matchId) {
          setState((current) => ({ ...current, commentaryStatus: 'unavailable' }))
        }
      })

    commentaryPromiseRef.current = request
    void request.finally(() => {
      if (commentaryPromiseRef.current === request) {
        commentaryPromiseRef.current = null
      }
    })
    return request
  }, [])

  const refresh = useCallback((signal) => {
    if (
      refreshPromiseRef.current
      && refreshMatchIdRef.current === requestedMatchId
    ) {
      return refreshPromiseRef.current
    }

    if (requestedMatchId && matchIdRef.current && matchIdRef.current !== requestedMatchId) {
      matchIdRef.current = null
      syncRef.current = new MatchUpdateBuffer()
      commentaryRef.current = []
      setState((current) => ({
        ...current,
        status: 'loading',
        match: null,
        balls: [],
        commentary: [],
        commentaryStatus: 'loading',
        predictionEvents: [],
        discussionEvents: [],
        error: null,
      }))
    }

    const request = (async () => {
      try {
        const matches = await fetchMatches(signal)
        if (signal.aborted) return

        const match = requestedMatchId
          ? matches.find((item) => item.id === requestedMatchId) ?? null
          : matches.find((item) => item.status === 'LIVE')
            ?? matches.find((item) => item.id === DEMO_MATCH_ID)
            ?? matches[0]
            ?? null
        if (!match) {
          matchIdRef.current = null
          syncRef.current = new MatchUpdateBuffer()
          recoveryPendingRef.current = false
          setState({
            status: requestedMatchId ? 'not-found' : 'empty',
            connectionStatus: connectionStatusRef.current,
            matches,
            match: null,
            balls: [],
            commentary: [],
            commentaryStatus: 'ready',
            predictionEvents: [],
            discussionEvents: [],
            error: null,
          })
          commentaryRef.current = []
          return
        }

        if (matchIdRef.current !== match.id) {
          matchIdRef.current = match.id
          commentaryRef.current = []
          syncRef.current = new MatchUpdateBuffer({
            match,
            cursor: Math.max(0, match.lastDeliverySeq - DISPLAYED_BALLS),
          })
          setState((current) => ({
            ...current,
            commentary: [],
            commentaryStatus: 'loading',
            predictionEvents: [],
            discussionEvents: [],
          }))
        }

        let hasMore = true
        while (hasMore && !signal.aborted) {
          const cursorBeforeRequest = syncRef.current.cursor
          const history = await fetchMatchBalls(
            match.id,
            cursorBeforeRequest,
            HISTORY_PAGE_SIZE,
            signal,
          )
          const page = syncRef.current.applySnapshot(
            match,
            history.balls ?? [],
            history.nextCursor ?? cursorBeforeRequest,
          )
          hasMore = Boolean(history.hasMore)
          if (hasMore && page.cursor === cursorBeforeRequest && (history.balls ?? []).length === 0) {
            throw new Error('Ball history pagination made no progress.')
          }
        }
        if (signal.aborted) return

        const sync = syncRef.current.drain()
        recoveryPendingRef.current = isRecoveryRequired(sync)
        publishSyncState(matches)
        await loadCommentary(signal, match.id)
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
    refreshMatchIdRef.current = requestedMatchId
    void request.finally(() => {
      if (refreshPromiseRef.current === request) {
        refreshPromiseRef.current = null
        refreshMatchIdRef.current = null
      }
    })
    return request
  }, [loadCommentary, publishSyncState, requestedMatchId])

  const reconcileEvents = useCallback((signal) => {
    if (reconcilePromiseRef.current) {
      return reconcilePromiseRef.current
    }

    const reconciliation = (async () => {
      if (refreshPromiseRef.current) {
        await refreshPromiseRef.current
      }
      if (signal.aborted) return

      let sync = syncRef.current.drain()
      publishSyncState()
      recoveryPendingRef.current = isRecoveryRequired(sync)
      if (!recoveryPendingRef.current) return

      await refresh(signal)
      if (signal.aborted) return
      sync = syncRef.current.drain()
      publishSyncState()
      recoveryPendingRef.current = isRecoveryRequired(sync)
    })()

    reconcilePromiseRef.current = reconciliation
    void reconciliation.finally(() => {
      if (reconcilePromiseRef.current === reconciliation) {
        reconcilePromiseRef.current = null
      }
    })
    return reconciliation
  }, [publishSyncState, refresh])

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
      if (event.type === 'COMMENTARY') {
        if (!event.commentary) return
        commentaryRef.current = mergeCommentary(commentaryRef.current, [event.commentary])
        setState((current) => ({
          ...current,
          commentary: commentaryRef.current,
          commentaryStatus: 'ready',
        }))
        return
      }
      if (event.type === 'PREDICTION_RESOLVED' && event.prediction) {
        setState((current) => ({
          ...current,
          predictionEvents: mergePredictionResults(current.predictionEvents, [event.prediction]),
        }))
        return
      }
      if (event.type === 'DISCUSSION_MESSAGE' && event.discussionMessage) {
        setState((current) => ({
          ...current,
          discussionEvents: mergeDiscussionMessages(
            current.discussionEvents,
            [event.discussionMessage],
          ),
        }))
        return
      }
      if (!syncRef.current.enqueue(event)) return
      await reconcileEvents(controller.signal)
    }

    const openSocket = () => {
      if (stopped || socket || !matchIdRef.current) return
      setConnectionStatus(retryDelay === 1000 ? 'connecting' : 'reconnecting')
      try {
        socket = connectToMatchUpdates(matchIdRef.current, syncRef.current.cursor)
      } catch {
        scheduleReconnect()
        return
      }

      socket.onopen = async () => {
        retryDelay = 1000
        recoveryPendingRef.current = true
        setState((current) => ({ ...current, syncStatus: 'catching-up' }))
        setConnectionStatus('connected')
        await refresh(controller.signal)
        await loadCommentary(controller.signal)
        await reconcileEvents(controller.signal)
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
      await loadCommentary(controller.signal)
      await reconcileEvents(controller.signal)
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
  }, [loadCommentary, reconcileEvents, refresh, retryCount, setConnectionStatus])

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
