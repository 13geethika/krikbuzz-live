import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchDiscussion,
  postMatchDiscussionMessage,
  replyToMatchDiscussionMessage,
} from '../../../services/api/matches.js'
import useAuth from '../../auth/hooks/useAuth.js'
import { validateChatMessage } from '../../../utils/validation.js'
import { mergeDiscussionMessages } from '../../live-score/hooks/matchUpdates.js'

const PAGE_SIZE = 20

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    const serverMessage = error.response?.data?.message
    if (error.response?.status === 401) return 'Please sign in to post in match chat.'
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 400) return 'Check the message and try again.'
    if (error.response?.status === 422) {
      return serverMessage || 'That message was blocked by our AI moderation policy.'
    }
    if (error.response?.status === 429) {
      return serverMessage || 'Rate limit exceeded (5 messages per 10 seconds). Please wait before posting again.'
    }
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
  const { user, isAuthenticated } = useAuth()
  const [messages, setMessages] = useState([])
  const [loading, setLoading] = useState(true)
  const [loadingOlder, setLoadingOlder] = useState(false)
  const [hasOlder, setHasOlder] = useState(false)
  const [error, setError] = useState(null)
  const [errorRecoverable, setErrorRecoverable] = useState(false)
  const [content, setContent] = useState('')
  const [validationError, setValidationError] = useState(null)
  const [replyTarget, setReplyTarget] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [retryCount, setRetryCount] = useState(0)
  const syncedCursorRef = useRef(0)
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
    setMessages((current) => mergeDiscussionMessages(current, incoming, Number.POSITIVE_INFINITY))
  }, [])

  const advanceSyncedCursor = useCallback((incoming) => {
    syncedCursorRef.current = Math.max(
      syncedCursorRef.current,
      ...incoming.map((message) => message.id),
      0,
    )
  }, [])

  const loadLatest = useCallback(async (signal) => {
    try {
      const page = await fetchMatchDiscussion(matchId, { limit: PAGE_SIZE }, signal)
      if (signal?.aborted) return
      const incoming = page.messages ?? []
      mergeMessages(incoming)
      advanceSyncedCursor(incoming)
      initialLoadedRef.current = true
      setHasOlder(Boolean(page.hasMore))
      setError(null)
      setErrorRecoverable(false)
      setLoading(false)
    } catch (loadError) {
      if (!signal?.aborted) {
        setError(getErrorMessage(loadError))
        setErrorRecoverable(true)
        setLoading(false)
      }
    }
  }, [advanceSyncedCursor, matchId, mergeMessages])

  const recoverMissed = useCallback((signal) => {
    if (!initialLoadedRef.current) return Promise.resolve()
    const runRecovery = async () => {
      try {
        let cursor = syncedCursorRef.current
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
          advanceSyncedCursor(incoming)
          const nextCursor = page.nextCursor
          hasMore = Boolean(page.hasMore)
          if (hasMore && (!nextCursor || nextCursor <= cursor)) {
            throw new Error('Discussion recovery pagination made no progress.')
          }
          cursor = nextCursor ?? Math.max(cursor, ...incoming.map((message) => message.id))
          syncedCursorRef.current = Math.max(syncedCursorRef.current, cursor)
        }
        setError(null)
        setErrorRecoverable(false)
      } catch (recoveryError) {
        if (!signal?.aborted) {
          setError(getErrorMessage(recoveryError))
          setErrorRecoverable(true)
        }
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
  }, [advanceSyncedCursor, matchId, mergeMessages])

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

  const loadOlder = async () => {
    if (loadingOlder || !hasOlder || displayedMessages.length === 0) return
    setLoadingOlder(true)
    try {
      const oldestId = Math.min(...displayedMessages.map((message) => message.id))
      const page = await fetchMatchDiscussion(matchId, { beforeId: oldestId, limit: PAGE_SIZE })
      mergeMessages(page.messages ?? [])
      setHasOlder(Boolean(page.hasMore))
      setError(null)
      setErrorRecoverable(false)
    } catch (loadError) {
      setError(getErrorMessage(loadError))
      setErrorRecoverable(true)
    } finally {
      setLoadingOlder(false)
    }
  }

  const updateContent = useCallback((value) => {
    setContent(value)
    if (validationError) {
      setValidationError(validateChatMessage(value))
    }
  }, [validationError])

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!isAuthenticated || submitting) return
    const nextError = validateChatMessage(content)
    if (nextError) {
      setValidationError(nextError)
      return
    }
    const trimmed = content.trim()
    setValidationError(null)
    setSubmitting(true)
    setError(null)
    setErrorRecoverable(false)
    try {
      const request = { content: trimmed }
      const saved = replyTarget
        ? await replyToMatchDiscussionMessage(matchId, replyTarget.id, request)
        : await postMatchDiscussionMessage(matchId, request)
      mergeMessages([saved])
      setContent('')
      setReplyTarget(null)
    } catch (submitError) {
      setError(getErrorMessage(submitError))
      setErrorRecoverable(false)
    } finally {
      setSubmitting(false)
    }
  }

  const retry = () => {
    setLoading(true)
    setError(null)
    setErrorRecoverable(false)
    setRetryCount((count) => count + 1)
  }

  return {
    content,
    displayedMessages,
    error,
    errorRecoverable,
    hasOlder,
    handleSubmit,
    isAuthenticated,
    loading,
    loadingOlder,
    loadOlder,
    replyTarget,
    retry,
    setContent: updateContent,
    setReplyTarget,
    submitting,
    user,
    validationError,
  }
}
