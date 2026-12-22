import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchDiscussion,
  postMatchDiscussionMessage,
  replyToMatchDiscussionMessage,
} from '../../../services/api/matches.js'
import { mergeDiscussionMessages } from '../../live-score/hooks/matchUpdates.js'
import { getOrCreateLocalParticipantId } from '../../predictions/hooks/predictionParticipant.js'

const PAGE_SIZE = 20

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 400) return 'Check the message and try again.'
    if (error.response?.status === 422) return 'That message was blocked by the demo moderation filter.'
    if (error.response?.status === 429) return 'You are sending messages too quickly. Please wait before posting again.'
    return 'Discussion is unavailable right now. Please try again.'
  }
  return error instanceof Error ? error.message : 'Discussion is unavailable right now.'
}

export default function useMatchDiscussion({
  matchId,
  connectionStatus,
  discussionEvents,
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
  const [messages, setMessages] = useState([])
  const [loading, setLoading] = useState(true)
  const [loadingOlder, setLoadingOlder] = useState(false)
  const [hasOlder, setHasOlder] = useState(false)
  const [error, setError] = useState(null)
  const [content, setContent] = useState('')
  const [replyTarget, setReplyTarget] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [retryCount, setRetryCount] = useState(0)
  const latestIdRef = useRef(0)
  const recoveryRef = useRef(null)
  const initialLoadedRef = useRef(false)
  const connectionStatusRef = useRef(connectionStatus)
  const liveMessages = useMemo(
    () => discussionEvents.filter((message) => message.matchId === matchId),
    [discussionEvents, matchId],
  )
  const displayedMessages = useMemo(
    () => mergeDiscussionMessages(messages, liveMessages, Number.POSITIVE_INFINITY),
    [liveMessages, messages],
  )

  const mergeMessages = useCallback((incoming) => {
    latestIdRef.current = Math.max(
      latestIdRef.current,
      ...incoming.map((message) => message.id),
      0,
    )
    setMessages((current) => mergeDiscussionMessages(current, incoming, Number.POSITIVE_INFINITY))
  }, [])

  const loadLatest = useCallback(async (signal) => {
    try {
      const page = await fetchMatchDiscussion(matchId, { limit: PAGE_SIZE }, signal)
      if (signal?.aborted) return
      mergeMessages(page.messages ?? [])
      initialLoadedRef.current = true
      setHasOlder(Boolean(page.hasMore))
      setError(null)
      setLoading(false)
    } catch (loadError) {
      if (!signal?.aborted) {
        setError(getErrorMessage(loadError))
        setLoading(false)
      }
    }
  }, [matchId, mergeMessages])

  const recoverMissed = useCallback((signal) => {
    if (!initialLoadedRef.current) return Promise.resolve()
    const runRecovery = async () => {
      try {
        let cursor = latestIdRef.current
        let hasMore = true
        while (hasMore && !signal?.aborted) {
          const page = await fetchMatchDiscussion(
            matchId,
            { afterId: cursor, limit: PAGE_SIZE },
            signal,
          )
          if (signal?.aborted) return
          const incoming = page.messages ?? []
          if (incoming.length === 0) break
          mergeMessages(incoming)
          const nextCursor = page.nextCursor
          hasMore = Boolean(page.hasMore)
          if (hasMore && (!nextCursor || nextCursor <= cursor)) {
            throw new Error('Discussion recovery pagination made no progress.')
          }
          cursor = nextCursor ?? Math.max(cursor, ...incoming.map((message) => message.id))
        }
        setError(null)
      } catch (recoveryError) {
        if (!signal?.aborted) setError(getErrorMessage(recoveryError))
      }
    }
    const precedingRecovery = recoveryRef.current
    const recovery = precedingRecovery
      ? precedingRecovery.catch(() => undefined).then(() => {
        if (!signal?.aborted) return runRecovery()
        return undefined
      })
      : runRecovery()
    recoveryRef.current = recovery
    void recovery.finally(() => {
      if (recoveryRef.current === recovery) recoveryRef.current = null
    })
    return recovery
  }, [matchId, mergeMessages])

  useEffect(() => {
    connectionStatusRef.current = connectionStatus
  }, [connectionStatus])

  useEffect(() => {
    if (!enabled) return undefined
    const controller = new AbortController()
    const loadAndRecover = async () => {
      await loadLatest(controller.signal)
      if (initialLoadedRef.current && connectionStatusRef.current === 'connected') {
        await recoverMissed(controller.signal)
      }
    }
    void loadAndRecover()
    return () => controller.abort()
  }, [enabled, loadLatest, recoverMissed, retryCount])

  useEffect(() => {
    if (!enabled) return undefined
    const controller = new AbortController()
    const recover = () => void recoverMissed(controller.signal)
    if (connectionStatus === 'connected') {
      recover()
      return () => controller.abort()
    }
    const pollTimer = setInterval(recover, 3000)
    return () => {
      controller.abort()
      clearInterval(pollTimer)
    }
  }, [connectionStatus, enabled, recoverMissed])

  useEffect(() => {
    latestIdRef.current = Math.max(
      latestIdRef.current,
      ...liveMessages.map((message) => message.id),
      0,
    )
  }, [liveMessages])

  const loadOlder = async () => {
    if (loadingOlder || !hasOlder || displayedMessages.length === 0) return
    setLoadingOlder(true)
    try {
      const oldestId = Math.min(...displayedMessages.map((message) => message.id))
      const page = await fetchMatchDiscussion(matchId, { beforeId: oldestId, limit: PAGE_SIZE })
      mergeMessages(page.messages ?? [])
      setHasOlder(Boolean(page.hasMore))
      setError(null)
    } catch (loadError) {
      setError(getErrorMessage(loadError))
    } finally {
      setLoadingOlder(false)
    }
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    const trimmed = content.trim()
    if (!participant.id || !trimmed || submitting) return
    setSubmitting(true)
    setError(null)
    try {
      const request = { participantId: participant.id, content: trimmed }
      const saved = replyTarget
        ? await replyToMatchDiscussionMessage(matchId, replyTarget.id, request)
        : await postMatchDiscussionMessage(matchId, request)
      mergeMessages([saved])
      setContent('')
      setReplyTarget(null)
    } catch (submitError) {
      setError(getErrorMessage(submitError))
    } finally {
      setSubmitting(false)
    }
  }

  const retry = () => {
    setLoading(true)
    setError(null)
    setRetryCount((count) => count + 1)
  }

  return {
    content,
    displayedMessages,
    error,
    hasOlder,
    handleSubmit,
    loading,
    loadingOlder,
    loadOlder,
    participant,
    replyTarget,
    retry,
    setContent,
    setReplyTarget,
    submitting,
  }
}
