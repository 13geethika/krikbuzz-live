import assert from 'node:assert/strict'
import test from 'node:test'
import { applyMatchUpdate } from '../src/hooks/matchUpdates.js'

test('applies live score updates and appends a delivery only once', () => {
  const match = { id: 'demo', totalRuns: 4, wickets: 0, innings: [] }
  const ball = { seq: 5, totalRuns: 1 }
  const event = {
    type: 'DELIVERY',
    score: { totalRuns: 5, wickets: 0, lastDeliverySeq: 5 },
    delivery: ball,
  }

  const firstUpdate = applyMatchUpdate(match, [], event)
  const duplicateUpdate = applyMatchUpdate(firstUpdate.match, firstUpdate.balls, event)

  assert.equal(duplicateUpdate.match.totalRuns, 5)
  assert.equal(duplicateUpdate.match.lastDeliverySeq, 5)
  assert.deepEqual(duplicateUpdate.balls, [ball])
})

test('records completed innings when a lifecycle event arrives', () => {
  const match = { id: 'demo', currentInnings: 1, totalRuns: 120, innings: [] }
  const completedInnings = {
    innings: 1,
    battingTeam: 'Harbor Hawks',
    runs: 120,
    wickets: 10,
    overs: '19.4',
    completed: true,
  }

  const update = applyMatchUpdate(match, [], {
    type: 'INNINGS_COMPLETED',
    score: { currentInnings: 2, totalRuns: 0, targetRuns: 121 },
    completedInnings,
  })

  assert.equal(update.match.currentInnings, 2)
  assert.equal(update.match.targetRuns, 121)
  assert.deepEqual(update.match.innings, [completedInnings])
  assert.deepEqual(update.balls, [])
})
