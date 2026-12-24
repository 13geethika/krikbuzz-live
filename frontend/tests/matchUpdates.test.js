import assert from 'node:assert/strict'
import test from 'node:test'
import {
  applyMatchUpdate,
  MatchUpdateBuffer,
  mergeCommentary,
  mergeDiscussionMessages,
  mergePredictionResults,
} from '../src/modules/live-score/hooks/matchUpdates.js'

function createMatch(overrides = {}) {
  return {
    id: 'demo',
    status: 'LIVE',
    currentInnings: 1,
    totalRuns: 0,
    wickets: 0,
    legalBalls: 0,
    lastDeliverySeq: 0,
    innings: [],
    ...overrides,
  }
}

function deliveryEvent(seq, score = {}) {
  return {
    type: 'DELIVERY',
    matchId: 'demo',
    seq,
    score: createMatch({ lastDeliverySeq: seq, totalRuns: seq, ...score }),
    delivery: { seq, innings: 1, overNumber: 0, ballNumber: seq, totalRuns: 1 },
  }
}

function inningsEvent(seq, type, score, completedInnings = null) {
  return { type, matchId: 'demo', seq, score, completedInnings }
}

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
    battingTeam: 'Mumbai Indians',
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

test('buffers a delivery received while the initial REST snapshot is loading', () => {
  const buffer = new MatchUpdateBuffer({ match: createMatch(), cursor: 0 })
  buffer.enqueue(deliveryEvent(1))

  const recovered = buffer.applySnapshot(createMatch(), [], 0)

  assert.equal(recovered.cursor, 1)
  assert.equal(recovered.match.totalRuns, 1)
  assert.deepEqual(recovered.balls.map((ball) => ball.seq), [1])
})

test('recovers deliveries that arrive while a REST history page is in flight', () => {
  const buffer = new MatchUpdateBuffer({
    match: createMatch({ lastDeliverySeq: 1, totalRuns: 1 }),
    balls: [{ seq: 1, totalRuns: 1 }],
    cursor: 1,
  })
  buffer.enqueue(deliveryEvent(3))
  assert.equal(buffer.drain().needsRecovery, true)

  const recovered = buffer.applySnapshot(
    createMatch({ lastDeliverySeq: 2, totalRuns: 2 }),
    [{ seq: 2, totalRuns: 1 }],
    2,
  )

  assert.equal(recovered.cursor, 3)
  assert.equal(recovered.match.totalRuns, 3)
  assert.deepEqual(recovered.balls.map((ball) => ball.seq), [1, 2, 3])
  assert.equal(recovered.needsRecovery, false)
})

test('ignores duplicate delivery and lifecycle events', () => {
  const buffer = new MatchUpdateBuffer({ match: createMatch(), cursor: 0 })
  const delivery = deliveryEvent(1)
  const completedInnings = { innings: 1, runs: 1, wickets: 0, legalBalls: 1, completed: true }
  const lifecycle = inningsEvent(
    1,
    'INNINGS_COMPLETED',
    createMatch({ lastDeliverySeq: 1, totalRuns: 1 }),
    completedInnings,
  )

  assert.equal(buffer.enqueue(delivery), true)
  assert.equal(buffer.enqueue(delivery), false)
  buffer.drain()
  assert.equal(buffer.enqueue(lifecycle), true)
  buffer.drain()
  assert.equal(buffer.enqueue(lifecycle), false)
  assert.equal(buffer.getSnapshot().balls.length, 1)
})

test('orders out-of-order deliveries and applies lifecycle events after their delivery', () => {
  const buffer = new MatchUpdateBuffer({ match: createMatch(), cursor: 0 })
  const secondDelivery = deliveryEvent(2)
  const completedInnings = { innings: 1, runs: 2, wickets: 0, legalBalls: 2, completed: true }
  const transition = inningsEvent(
    2,
    'INNINGS_COMPLETED',
    createMatch({ currentInnings: 2, lastDeliverySeq: 2, targetRuns: 3 }),
    completedInnings,
  )

  buffer.enqueue(secondDelivery)
  buffer.enqueue(transition)
  assert.equal(buffer.drain().needsRecovery, true)
  buffer.enqueue(deliveryEvent(1))

  const result = buffer.drain()
  assert.equal(result.cursor, 2)
  assert.equal(result.match.currentInnings, 2)
  assert.equal(result.match.targetRuns, 3)
  assert.deepEqual(result.balls.map((ball) => ball.seq), [1, 2])
  assert.deepEqual(result.match.innings, [completedInnings])
})

test('reconciles an innings-completion event with the REST snapshot after reconnect', () => {
  const completedInnings = {
    innings: 1,
    runs: 120,
    wickets: 10,
    legalBalls: 118,
    completed: true,
  }
  const buffer = new MatchUpdateBuffer({
    match: createMatch({ lastDeliverySeq: 6, totalRuns: 120, wickets: 10 }),
    cursor: 5,
  })
  buffer.enqueue(inningsEvent(
    6,
    'INNINGS_COMPLETED',
    createMatch({ currentInnings: 2, lastDeliverySeq: 6, targetRuns: 121 }),
    completedInnings,
  ))

  const result = buffer.applySnapshot(
    createMatch({
      currentInnings: 2,
      lastDeliverySeq: 6,
      targetRuns: 121,
      innings: [completedInnings],
    }),
    [{ seq: 6, totalRuns: 0 }],
    6,
  )

  assert.equal(result.match.currentInnings, 2)
  assert.equal(result.match.targetRuns, 121)
  assert.deepEqual(result.match.innings, [completedInnings])
  assert.equal(result.awaitingDelivery, false)
})

test('keeps a completed match authoritative when reconnect follows a disconnection', () => {
  const finalInnings = {
    innings: 2,
    runs: 121,
    wickets: 4,
    legalBalls: 90,
    completed: true,
    result: 'Chennai Super Kings won by 6 wickets',
  }
  const buffer = new MatchUpdateBuffer({
    match: createMatch({ currentInnings: 2, lastDeliverySeq: 6 }),
    cursor: 6,
  })
  const completed = buffer.applySnapshot(
    createMatch({
      status: 'COMPLETED',
      currentInnings: 2,
      lastDeliverySeq: 7,
      totalRuns: 121,
      result: finalInnings.result,
      innings: [finalInnings],
    }),
    [{ seq: 7, totalRuns: 1 }],
    7,
  )

  buffer.enqueue(inningsEvent(
    6,
    'INNINGS_COMPLETED',
    createMatch({ status: 'LIVE', currentInnings: 2, lastDeliverySeq: 6 }),
    { innings: 1, runs: 120, wickets: 10, legalBalls: 120, completed: true },
  ))
  const reconciled = buffer.drain()

  assert.equal(completed.match.status, 'COMPLETED')
  assert.equal(reconciled.match.status, 'COMPLETED')
  assert.equal(reconciled.match.result, finalInnings.result)
  assert.equal(reconciled.match.lastDeliverySeq, 7)
  assert.equal(reconciled.cursor, 7)
})

test('preserves historical innings when a later cycle reuses innings numbers', () => {
  const firstCycleInnings = {
    cycleNumber: 1,
    innings: 1,
    runs: 142,
    wickets: 10,
    completed: true,
  }
  const secondCycleInnings = {
    cycleNumber: 2,
    innings: 1,
    runs: 88,
    wickets: 4,
    completed: true,
  }
  const match = createMatch({
    currentCycle: 2,
    currentInnings: 1,
    innings: [firstCycleInnings],
  })

  const update = applyMatchUpdate(match, [], {
    type: 'INNINGS_COMPLETED',
    score: { currentCycle: 2, currentInnings: 2, lastDeliverySeq: 13 },
    completedInnings: secondCycleInnings,
  })

  assert.deepEqual(update.match.innings, [firstCycleInnings, secondCycleInnings])
  assert.equal(update.match.currentCycle, 2)
  assert.equal(update.match.currentInnings, 2)
})

test('merges REST and live commentary newest-first without duplicate events', () => {
  const first = {
    id: 1,
    matchId: 'demo',
    deliverySeq: 4,
    eventType: 'BOUNDARY',
    createdAt: '2025-01-01T10:00:00Z',
    text: 'Four.',
  }
  const second = {
    id: 2,
    matchId: 'demo',
    deliverySeq: 5,
    eventType: 'WICKET',
    createdAt: '2025-01-01T10:00:01Z',
    text: 'Wicket.',
  }

  assert.deepEqual(mergeCommentary([first], [first, second]), [second, first])
})

test('keeps the newest representation when a REST response and socket event duplicate', () => {
  const stored = {
    id: 1,
    matchId: 'demo',
    deliverySeq: 8,
    eventType: 'BOUNDARY',
    createdAt: '2025-01-01T10:00:00Z',
    text: 'Old commentary.',
  }
  const live = { ...stored, text: 'Updated commentary.' }

  const merged = mergeCommentary([stored], [live])

  assert.equal(merged.length, 1)
  assert.equal(merged[0].text, 'Updated commentary.')
})

test('deduplicates and orders live prediction resolution events', () => {
  const earlier = {
    id: 3,
    matchId: 'demo',
    participantId: 'local-demo-player-01',
    innings: 1,
    overNumber: 0,
    resolved: true,
    pointsAwarded: 10,
  }
  const later = { ...earlier, id: 4, overNumber: 1, pointsAwarded: 15 }

  const merged = mergePredictionResults([earlier], [later, earlier])

  assert.deepEqual(merged.map((prediction) => prediction.id), [4, 3])
  assert.equal(merged[0].pointsAwarded, 15)
})

test('deduplicates live discussion messages and keeps newest IDs first', () => {
  const first = {
    id: 8,
    matchId: 'demo',
    participantId: 'local-demo-player-01',
    content: 'First message.',
  }
  const second = { ...first, id: 9, content: 'A newer reply.' }

  const merged = mergeDiscussionMessages([first], [second, first])

  assert.deepEqual(merged.map((message) => message.id), [9, 8])
  assert.equal(merged.length, 2)
})
