import { Link, useLocation } from 'react-router-dom'
import useMatchDiscussion from '../hooks/useMatchDiscussion.js'

function formatTimestamp(value) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? 'Time unavailable' : date.toLocaleString()
}

export default function MatchDiscussionPanel({
  matchId,
  connectionStatus,
  discussionEvents = [],
  enabled = true,
}) {
  const location = useLocation()
  const fromPath = `${location.pathname}${location.search}`
  const {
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
    setContent,
    setReplyTarget,
    submitting,
    user,
    validationError,
  } = useMatchDiscussion({ matchId, connectionStatus, discussionEvents, enabled })

  return (
    <section className="match-discussion-panel" aria-labelledby="match-discussion-title">
      <div className="ball-history-heading">
        <h4 id="match-discussion-title">Match discussion</h4>
        <span>{connectionStatus === 'connected' ? 'Live' : 'REST recovery active'}</span>
      </div>
      <p className="match-discussion-intro">
        {isAuthenticated ? (
          <>
            Chatting as <strong>{user.name}</strong>
            {' '}· Rate limit: 5 messages per 10 seconds · Moderation policy active.
          </>
        ) : (
          'Live fan chat · Sign in to post messages or reply.'
        )}
      </p>

      {error && (
        <div className="match-discussion-error" role="alert">
          <p>{error}</p>
          {errorRecoverable && (
            <button type="button" className="retry-button" onClick={retry}>
              Retry
            </button>
          )}
        </div>
      )}

      {isAuthenticated ? (
        <>
          {replyTarget && (
            <div className="discussion-replying">
              <span>Replying to {replyTarget.displayName}</span>
              <button type="button" onClick={() => setReplyTarget(null)}>Cancel</button>
            </div>
          )}
          <form className="discussion-composer" onSubmit={handleSubmit} noValidate>
            <label className="visually-hidden" htmlFor={`discussion-input-${matchId}`}>Your message</label>
            <textarea
              id={`discussion-input-${matchId}`}
              value={content}
              maxLength={500}
              rows={3}
              placeholder="Share a thought about the match…"
              aria-invalid={Boolean(validationError)}
              aria-describedby={validationError ? `discussion-error-${matchId}` : undefined}
              onChange={(event) => setContent(event.target.value)}
            />
            {validationError && (
              <p className="field-error" id={`discussion-error-${matchId}`} role="alert">
                {validationError}
              </p>
            )}
            <div className="discussion-composer-footer">
              <span>{content.length}/500</span>
              <button type="submit" disabled={submitting}>
                {submitting ? 'Posting…' : replyTarget ? 'Post reply' : 'Post message'}
              </button>
            </div>
          </form>
        </>
      ) : (
        <div className="auth-callout">
          <span>Sign in as a fan or admin to join the live chat.</span>
          <div className="auth-callout__actions">
            <Link className="button button--quiet" to="/login" state={{ from: fromPath }}>Sign in</Link>
            <Link className="button button--accent" to="/signup" state={{ from: fromPath }}>Create account</Link>
          </div>
        </div>
      )}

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
              {isAuthenticated && (
                <button
                  type="button"
                  className="discussion-reply-button"
                  onClick={() => setReplyTarget(message)}
                >
                  Reply
                </button>
              )}
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
