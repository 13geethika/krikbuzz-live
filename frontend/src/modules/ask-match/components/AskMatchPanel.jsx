import { Link, useLocation } from 'react-router-dom'
import useAuth from '../../auth/hooks/useAuth.js'
import useAskMatch from '../hooks/useAskMatch.js'

const suggestedQuestions = [
  'Who is the top scorer?',
  'What is the required run rate?',
  'How many wickets remain?',
  'What happened in the recent deliveries?',
  'Summarize the match situation.',
]

export default function AskMatchPanel({ matchId }) {
  const location = useLocation()
  const fromPath = `${location.pathname}${location.search}`
  const { isAuthenticated } = useAuth()
  const {
    state,
    question,
    setQuestion,
    validationError,
    pending,
    submitQuestion,
    handleSubmit,
  } = useAskMatch(matchId)

  return (
    <section className="ask-match-panel" aria-labelledby="ask-match-title">
      <div className="ball-history-heading">
        <h4 id="ask-match-title">Ask the Match</h4>
        <span>Answers from match data</span>
      </div>
      <p className="ask-match-intro">
        Ask about the score, chase, wickets or recent deliveries. Answers use the persisted match state.
      </p>

      {!isAuthenticated ? (
        <div className="auth-callout">
          <span>Sign in to ask AI questions about this match.</span>
          <div className="auth-callout__actions">
            <Link className="button button--quiet" to="/login" state={{ from: fromPath }}>Sign in</Link>
            <Link className="button button--accent" to="/signup" state={{ from: fromPath }}>Create account</Link>
          </div>
        </div>
      ) : (
        <>
          <div className="ask-match-suggestions" aria-label="Suggested questions">
            {suggestedQuestions.map((suggestion) => (
              <button
                className="ask-match-suggestion"
                key={suggestion}
                type="button"
                disabled={pending}
                onClick={() => void submitQuestion(suggestion)}
              >
                {suggestion}
              </button>
            ))}
          </div>

          <ol className="ask-match-conversation" aria-label="Current match conversation" aria-live="polite">
            {state.messages.map((message) => (
              <li className="ask-match-exchange" key={message.id}>
                <p className="ask-match-question"><strong>You</strong>{message.question}</p>
                {message.status === 'loading' && (
                  <p className="ask-match-answer ask-match-answer--loading" role="status">
                    Checking the match data…
                  </p>
                )}
                {message.status === 'success' && (
                  <div className="ask-match-answer">
                    <p><strong>Ask the Match</strong>{message.answer}</p>
                    <span className="ask-match-source">
                      {message.source === 'GEMINI' ? 'Live Gemini AI' : 'Deterministic fallback'}
                    </span>
                  </div>
                )}
                {message.status === 'error' && (
                  <p className="ask-match-error" role="alert">{message.error}</p>
                )}
              </li>
            ))}
          </ol>

          <form className="ask-match-form" onSubmit={handleSubmit} noValidate>
            <label className="visually-hidden" htmlFor={`ask-match-question-${matchId}`}>
              Your match question
            </label>
            <textarea
              id={`ask-match-question-${matchId}`}
              value={question}
              maxLength={500}
              rows={2}
              placeholder="Ask a question about this match…"
              aria-invalid={Boolean(validationError)}
              aria-describedby={validationError ? `ask-match-error-${matchId}` : undefined}
              onChange={(event) => setQuestion(event.target.value)}
            />
            {validationError && (
              <p className="field-error" id={`ask-match-error-${matchId}`} role="alert">
                {validationError}
              </p>
            )}
            <div className="ask-match-form-footer">
              <span>{question.length}/500</span>
              <button type="submit" disabled={pending}>
                {pending ? 'Thinking…' : 'Ask'}
              </button>
            </div>
          </form>
        </>
      )}
    </section>
  )
}
