import assert from 'node:assert/strict'
import test from 'node:test'
import { askMatchReducer, initialAskMatchState } from '../src/modules/ask-match/hooks/askMatchState.js'

test('keeps a submitted question visible while the answer is loading, then records the response', () => {
  const pending = askMatchReducer(initialAskMatchState, {
    type: 'start',
    id: 1,
    question: 'What is the required run rate?',
  })

  assert.equal(pending.pendingId, 1)
  assert.equal(pending.messages[0].status, 'loading')

  const answered = askMatchReducer(pending, {
    type: 'success',
    id: 1,
    answer: '7.60 runs per over.',
    source: 'GEMINI',
  })

  assert.equal(answered.pendingId, null)
  assert.equal(answered.messages[0].question, 'What is the required run rate?')
  assert.equal(answered.messages[0].answer, '7.60 runs per over.')
  assert.equal(answered.messages[0].source, 'GEMINI')
})

test('retains previous answers and records an error for a later failed question', () => {
  const answered = askMatchReducer(initialAskMatchState, {
    type: 'start',
    id: 1,
    question: 'How many wickets remain?',
  })
  const successful = askMatchReducer(answered, {
    type: 'success',
    id: 1,
    answer: 'Seven wickets remain.',
    source: 'FALLBACK',
  })
  const pending = askMatchReducer(successful, {
    type: 'start',
    id: 2,
    question: 'What happened recently?',
  })
  const failed = askMatchReducer(pending, {
    type: 'failure',
    id: 2,
    error: 'The assistant is unavailable.',
  })

  assert.equal(failed.messages[0].answer, 'Seven wickets remain.')
  assert.equal(failed.messages[1].status, 'error')
  assert.equal(failed.messages[1].error, 'The assistant is unavailable.')
  assert.equal(failed.pendingId, null)
})
