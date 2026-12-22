import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import axios from 'axios'
import {
  fetchMatchDiscussion,
  postMatchDiscussionMessage,
  replyToMatchDiscussionMessage,
} from '../api/matches.js'
import { getOrCreateLocalParticipantId } from '../hooks/predictionParticipant.js'
import { mergeDiscussionMessages } from '../hooks/matchUpdates.js'

const PAGE_SIZE = 20

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 400) return 'Check the message and try again.'
    return 'Discussion is unavailable right now. Please try again.'
  }
  return error instanceof Error ? error.message : 'Discussion is unavailable right now.'
}

function formatTimestamp(value) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? 'Time unavailable' : date.toLocaleString()
}

export default function MatchDiscussionPanel({
  matchId,
  connectionStatus,
  discussionEvents = [],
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
    setMessages((current) => {
      const merged = mergeDiscussionMessages(current, incoming, Number.POSITIVE_INFINITY)
      return merged
    })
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
    const controller = new AbortController()
    const loadAndRecover = async () => {
      await loadLatest(controller.signal)
      if (initialLoadedRef.current && connectionStatusRef.current === 'connected') {
        await recoverMissed(controller.signal)
      }
    }
    void loadAndRecover()
    return () => controller.abort()
  }, [loadLatest, recoverMissed, retryCount])

  useEffect(() => {
    const controller = new AbortController()
    const recover = () => {
      void recoverMissed(controller.signal)
    }
    if (connectionStatus === 'connected') {
      recover()
      return () => controller.abort()
    }
    const pollTimer = setInterval(recover, 3000)
    return () => {
      controller.abort()
      if (pollTimer) clearInterval(pollTimer)
    }
  }, [connectionStatus, recoverMissed])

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

  return (
    <section className="match-discussion-panel" aria-labelledby="match-discussion-title">
      <div className="ball-history-heading">
        <h4 id="match-discussion-title">Match discussion</h4>
        <span>{connectionStatus === 'connected' ? 'Live' : 'REST recovery active'}</span>
      </div>
      <p className="match-discussion-intro">
        Playing as <strong>Local demo participant</strong>
        {participant.id && <span> · {participant.id.slice(-6)}</span>}
        {' '}· Messages remain open after the match ends.
      </p>

      {participant.error && <p className="match-discussion-error" role="alert">{participant.error}</p>}
      {error && (
        <div className="match-discussion-error" role="alert">
          <p>{error}</p>
          <button type="button" className="retry-button" onClick={retry}>
            Retry
          </button>
        </div>
      )}

      {replyTarget && (
        <div className="discussion-replying">
          <span>Replying to {replyTarget.displayName}</span>
          <button type="button" onClick={() => setReplyTarget(null)}>Cancel</button>
        </div>
      )}
      <form className="discussion-composer" onSubmit={handleSubmit}>
        <label className="visually-hidden" htmlFor={`discussion-input-${matchId}`}>Your message</label>
        <textarea
          id={`discussion-input-${matchId}`}
          value={content}
          maxLength={500}
          rows={3}
          placeholder="Share a thought about the match…"
          onChange={(event) => setContent(event.target.value)}
        />
        <div className="discussion-composer-footer">
          <span>{content.length}/500</span>
          <button type="submit" disabled={!participant.id || !content.trim() || submitting}>
            {submitting ? 'Posting…' : replyTarget ? 'Post reply' : 'Post message'}
          </button>
        </div>
      </form>

      {loading && displayedMessages.length === 0 && (
        <p className="match-discussion-state" role="status">Loading discussion…</p>
      )}
      {!loading && displayedMessages.length === 0 && !error && (
        <p className="match-discussion-state">No messages yet. Start the conversation.</p>
      )}
      {hasOlder && (
        <button
          className="discussion-load-older"
          type="button"
          onClick={loadOlder}
          disabled={loadingOlder}
        >
          {loadingOlder ? 'Loading older messages…' : 'Load older messages'}
        </button>
      )}
      {displayedMessages.length > 0 && (
        <ol className="discussion-message-list" aria-label="Match discussion messages">
          {displayedMessages.map((message) => (
            <li className="discussion-message" key={message.id}>
              <div className="discussion-message-meta">
                <strong>{message.displayName}</strong>
                <time dateTime={message.createdAt}>{formatTimestamp(message.createdAt)}</time>
              </div>
              {message.parentMessageId && (
                <p className="discussion-parent">Replying to {message.parentDisplayName}</p>
              )}
              <p className="discussion-message-content">{message.content}</p>
              <button
                type="button"
                className="discussion-reply-button"
                onClick={() => setReplyTarget(message)}
              >
                Reply
              </button>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
