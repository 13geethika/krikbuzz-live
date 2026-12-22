import assert from 'node:assert/strict'
import test from 'node:test'
import {
  fanPredictionReducer,
  initialFanPredictionState,
} from '../src/modules/predictions/hooks/fanPredictionState.js'
import { getOrCreateLocalParticipantId } from '../src/modules/predictions/hooks/predictionParticipant.js'
import { mergePredictionResults } from '../src/modules/live-score/hooks/matchUpdates.js'

const prediction = {
  id: 11,
  matchId: 'demo',
  participantId: 'local-demo-user-11',
  innings: 1,
  overNumber: 0,
  cycleNumber: 1,
  predictedRunBucket: 0,
  wicketInOver: false,
  resolved: false,
  pointsAwarded: 0,
}

test('preserves the local participant ID and creates one when missing', () => {
  const values = new Map()
  const storage = {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
  }
  const createId = () => '12345678-1234-1234-1234-123456789abc'

  const first = getOrCreateLocalParticipantId(storage, createId)
  const second = getOrCreateLocalParticipantId(storage, () => {
    throw new Error('an existing participant should be reused')
  })

  assert.equal(first, 'local-12345678-1234-1234-1234-123456789abc')
  assert.equal(second, first)
})

test('records a submission and applies its live resolution only once', () => {
  let state = fanPredictionReducer(initialFanPredictionState, { type: 'load-start' })
  state = fanPredictionReducer(state, {
    type: 'load-success',
    openPrediction: { open: true, innings: 1, overNumber: 0 },
    results: [],
    leaderboard: [],
  })
  state = fanPredictionReducer(state, { type: 'submit-start' })
  state = fanPredictionReducer(state, { type: 'submit-success', prediction })
  const resolved = {
    ...prediction,
    actualRuns: 4,
    actualRunBucket: 0,
    actualWicketInOver: false,
    pointsAwarded: 10,
    resolved: true,
  }

  state = fanPredictionReducer(state, { type: 'live-result', prediction: resolved })
  state = fanPredictionReducer(state, { type: 'live-result', prediction: resolved })

  assert.equal(state.submitting, false)
  assert.equal(state.results.length, 1)
  assert.equal(state.results[0].resolved, true)
  assert.equal(state.results[0].pointsAwarded, 10)
})

test('recovery results do not replace a newer live resolution', () => {
  const resolved = {
    ...prediction,
    resolved: true,
    actualRuns: 4,
    actualRunBucket: 0,
    pointsAwarded: 10,
  }
  const stale = { ...prediction, resolved: false, actualRuns: null, pointsAwarded: 0 }

  const merged = mergePredictionResults([resolved], [stale])

  assert.equal(merged.length, 1)
  assert.equal(merged[0].resolved, true)
  assert.equal(merged[0].pointsAwarded, 10)
})
