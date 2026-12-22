import { useReducer, useRef, useState } from 'react'
import axios from 'axios'
import { askMatch } from '../api/matches.js'
import { askMatchReducer, initialAskMatchState } from '../hooks/askMatchState.js'

const suggestedQuestions = [
  'What is the required run rate?',
  'How many wickets remain?',
  'What happened in the recent deliveries?',
  'Summarize the match situation.',
]

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 400) return 'Enter a question of 1–500 characters.'
    if (error.code === 'ECONNABORTED') return 'The assistant took too long to respond. Please try again.'
    return 'The match assistant is unavailable. Please try again.'
  }
  return 'The match assistant could not answer this question.'
}

export default function AskMatchPanel({ matchId }) {
  const [state, dispatch] = useReducer(askMatchReducer, initialAskMatchState)
  const [question, setQuestion] = useState('')
  const nextId = useRef(0)
  const pending = state.pendingId !== null

  const submitQuestion = async (value) => {
    const text = value.trim()
    if (!text || pending) return

    nextId.current += 1
    const id = nextId.current
    dispatch({ type: 'start', id, question: text })
    setQuestion('')

    try {
      const response = await askMatch(matchId, text)
      dispatch({
        type: 'success',
        id,
        answer: response.answer,
        source: response.source,
      })
    } catch (error) {
      dispatch({ type: 'failure', id, error: getErrorMessage(error) })
    }
  }

  const handleSubmit = (event) => {
    event.preventDefault()
    void submitQuestion(question)
  }

  return (
    <section className="ask-match-panel" aria-labelledby="ask-match-title">
      <div className="ball-history-heading">
        <h4 id="ask-match-title">Ask the Match</h4>
        <span>Answers from match data</span>
      </div>
      <p className="ask-match-intro">
        Ask about the score, chase, wickets or recent deliveries. Answers use the persisted match state.
      </p>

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
                  {message.source === 'GEMINI' ? 'Gemini assisted' : 'Verified-data fallback'}
                </span>
              </div>
            )}
            {message.status === 'error' && (
              <p className="ask-match-error" role="alert">{message.error}</p>
            )}
          </li>
        ))}
      </ol>

      <form className="ask-match-form" onSubmit={handleSubmit}>
        <label className="visually-hidden" htmlFor={`ask-match-question-${matchId}`}>
          Your match question
        </label>
        <textarea
          id={`ask-match-question-${matchId}`}
          value={question}
          maxLength={500}
          rows={2}
          placeholder="Ask a question about this match…"
          onChange={(event) => setQuestion(event.target.value)}
        />
        <div className="ask-match-form-footer">
          <span>{question.length}/500</span>
          <button type="submit" disabled={pending || !question.trim()}>
            {pending ? 'Thinking…' : 'Ask'}
          </button>
        </div>
      </form>
    </section>
  )
}
