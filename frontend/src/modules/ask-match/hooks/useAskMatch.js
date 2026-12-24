import { useCallback, useReducer, useRef, useState } from 'react'
import axios from 'axios'
import { askMatch } from '../../../services/api/matches.js'
import { validateQuestion } from '../../../utils/validation.js'
import { askMatchReducer, initialAskMatchState } from './askMatchState.js'

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response?.status === 401) return 'Please sign in to ask questions about this match.'
    if (error.response?.status === 404) return 'This match could not be found.'
    if (error.response?.status === 400) return 'Enter a question of 3–500 characters.'
    if (error.code === 'ECONNABORTED') return 'The assistant took too long to respond. Please try again.'
    return 'The match assistant is unavailable. Please try again.'
  }
  return 'The match assistant could not answer this question.'
}

export default function useAskMatch(matchId) {
  const [state, dispatch] = useReducer(askMatchReducer, initialAskMatchState)
  const [question, setQuestion] = useState('')
  const [validationError, setValidationError] = useState(null)
  const nextId = useRef(0)
  const pending = state.pendingId !== null

  const updateQuestion = useCallback((value) => {
    setQuestion(value)
    if (validationError) {
      setValidationError(validateQuestion(value))
    }
  }, [validationError])

  const submitQuestion = useCallback(async (value) => {
    if (pending) return
    const nextError = validateQuestion(value)
    if (nextError) {
      setValidationError(nextError)
      return
    }
    const text = value.trim()
    setValidationError(null)

    nextId.current += 1
    const id = nextId.current
    dispatch({ type: 'start', id, question: text })
    setQuestion('')

    try {
      const response = await askMatch(matchId, text)
      dispatch({ type: 'success', id, answer: response.answer, source: response.source })
    } catch (error) {
      dispatch({ type: 'failure', id, error: getErrorMessage(error) })
    }
  }, [matchId, pending])

  const handleSubmit = useCallback((event) => {
    event.preventDefault()
    void submitQuestion(question)
  }, [question, submitQuestion])

  return {
    state,
    question,
    setQuestion: updateQuestion,
    validationError,
    pending,
    submitQuestion,
    handleSubmit,
  }
}
