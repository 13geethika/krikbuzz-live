export function appendRecentBall(balls, ball, maximum = 50) {
  const uniqueBalls = new Map(balls.map((item) => [item.seq, item]))
  uniqueBalls.set(ball.seq, ball)
  return [...uniqueBalls.values()]
    .sort((left, right) => left.seq - right.seq)
    .slice(-maximum)
}

export function mergeCommentary(current = [], incoming = [], maximum = 50) {
  const unique = new Map()
  for (const item of [...current, ...incoming]) {
    if (!item || !item.matchId || !Number.isInteger(item.deliverySeq) || !item.eventType) continue
    unique.set(`${item.matchId}:${item.deliverySeq}:${item.eventType}`, item)
  }
  return [...unique.values()]
    .sort((left, right) => {
      const leftCreated = Date.parse(left.createdAt ?? '')
      const rightCreated = Date.parse(right.createdAt ?? '')
      if (Number.isFinite(leftCreated) && Number.isFinite(rightCreated) && leftCreated !== rightCreated) {
        return rightCreated - leftCreated
      }
      return right.deliverySeq - left.deliverySeq || (right.id ?? 0) - (left.id ?? 0)
    })
    .slice(0, maximum)
}

export function mergePredictionResults(current = [], incoming = [], maximum = 50) {
  const unique = new Map()
  for (const prediction of [...current, ...incoming]) {
    if (!prediction || !Number.isInteger(prediction.id) || !prediction.participantId) continue
    const previous = unique.get(prediction.id)
    if (!previous || !previous.resolved || prediction.resolved) {
      unique.set(prediction.id, prediction)
    }
  }
  return [...unique.values()]
    .sort((left, right) => right.innings - left.innings
      || right.overNumber - left.overNumber
      || (right.cycleNumber ?? 1) - (left.cycleNumber ?? 1)
      || right.id - left.id)
    .slice(0, maximum)
}

export function mergeDiscussionMessages(current = [], incoming = [], maximum = 100) {
  const unique = new Map()
  for (const message of [...current, ...incoming]) {
    if (!message || !Number.isSafeInteger(message.id) || !message.matchId) continue
    unique.set(message.id, message)
  }
  return [...unique.values()]
    .sort((left, right) => right.id - left.id)
    .slice(0, maximum)
}

function mergeInnings(currentInnings = [], incomingInnings = []) {
  const inningsKey = (innings) => `${innings.cycleNumber ?? 1}:${innings.innings}`
  const inningsByNumber = new Map(currentInnings.map((innings) => [inningsKey(innings), innings]))
  incomingInnings.forEach((incoming) => {
    const key = inningsKey(incoming)
    const current = inningsByNumber.get(key)
    if (!current || (!current.completed && (
      incoming.completed
      || incoming.legalBalls > current.legalBalls
      || (incoming.legalBalls === current.legalBalls && incoming.runs > current.runs)
    ))) {
      inningsByNumber.set(key, incoming)
    }
  })
  return [...inningsByNumber.values()].sort((left, right) =>
    (left.cycleNumber ?? 1) - (right.cycleNumber ?? 1) || left.innings - right.innings,
  )
}

export function mergeMatchSnapshot(current, incoming) {
  if (!current) return incoming
  if (!incoming) return current

  const currentSequence = current.lastDeliverySeq ?? 0
  const incomingSequence = incoming.lastDeliverySeq ?? 0
  const currentCycle = current.currentCycle ?? 1
  const incomingCycle = incoming.currentCycle ?? 1
  const incomingIsNewer = incomingSequence > currentSequence
    || (incomingSequence === currentSequence && incomingCycle > currentCycle)
    || (incomingSequence === currentSequence && incomingCycle === currentCycle
      && incoming.currentInnings > current.currentInnings)
    || (incomingSequence === currentSequence
      && incomingCycle === currentCycle
      && incoming.currentInnings === current.currentInnings
      && incoming.status === 'COMPLETED'
      && current.status !== 'COMPLETED')
  const merged = incomingIsNewer
    ? { ...current, ...incoming }
    : { ...incoming, ...current }

  merged.innings = mergeInnings(current.innings, incoming.innings)
  if (current.status === 'COMPLETED' && incomingCycle <= currentCycle) {
    merged.status = 'COMPLETED'
    merged.result = current.result ?? merged.result
  }
  merged.lastDeliverySeq = Math.max(currentSequence, incomingSequence)
  merged.currentCycle = Math.max(currentCycle, incomingCycle)
  merged.currentInnings = incomingCycle > currentCycle
    ? incoming.currentInnings
    : Math.max(current.currentInnings ?? 0, incoming.currentInnings ?? 0)
  return merged
}

export function applyMatchUpdate(match, balls, event) {
  let updatedMatch = event.score
    ? mergeMatchSnapshot(match, { ...match, ...event.score })
    : match
  if (event.completedInnings && updatedMatch) {
    const key = (innings) => `${innings.cycleNumber ?? updatedMatch.currentCycle ?? 1}:${innings.innings}`
    const innings = new Map((updatedMatch.innings ?? []).map((item) => [key(item), item]))
    innings.set(key(event.completedInnings), event.completedInnings)
    updatedMatch = {
      ...updatedMatch,
      innings: [...innings.values()].sort((left, right) =>
        (left.cycleNumber ?? 1) - (right.cycleNumber ?? 1) || left.innings - right.innings,
      ),
    }
  }

  const updatedBalls = (event.type === 'DELIVERY' || event.type === 'ball') && event.delivery
    ? appendRecentBall(balls, event.delivery)
    : balls

  return { match: updatedMatch, balls: updatedBalls }
}

const LIFECYCLE_ORDER = {
  INNINGS_COMPLETED: 1,
  MATCH_COMPLETED: 2,
  CYCLE_STARTED: 3,
}

export class MatchUpdateBuffer {
  constructor({ match = null, balls = [], cursor = 0 } = {}) {
    this.match = match
    this.balls = balls
    this.cursor = cursor
    this.pendingDeliveries = new Map()
    this.pendingLifecycle = new Map()
    this.processedLifecycle = new Set()
  }

  applySnapshot(match, balls, cursor) {
    this.match = mergeMatchSnapshot(this.match, match)
    for (const ball of balls ?? []) {
      this.balls = appendRecentBall(this.balls, ball)
    }
    this.cursor = Math.max(this.cursor, cursor ?? 0)
    for (const seq of this.pendingDeliveries.keys()) {
      if (seq <= this.cursor) this.pendingDeliveries.delete(seq)
    }
    return this.drain()
  }

  enqueue(event) {
    if (!event || !Number.isInteger(event.seq) || event.seq < 1) return false
    if (this.match?.id && event.matchId !== this.match.id) return false
    if (event.type === 'ball') event = { ...event, type: 'DELIVERY' }

    if (event.type === 'DELIVERY') {
      if (event.seq <= this.cursor || this.pendingDeliveries.has(event.seq)) return false
      this.pendingDeliveries.set(event.seq, event)
      return true
    }

    if (!['INNINGS_COMPLETED', 'MATCH_COMPLETED', 'CYCLE_STARTED'].includes(event.type)) return false
    const key = `${event.seq}:${event.type}`
    if (event.seq < 1 || this.pendingLifecycle.has(key) || this.processedLifecycle.has(key)) return false
    this.pendingLifecycle.set(key, event)
    return true
  }

  drain() {
    let progressed = true
    while (progressed) {
      progressed = false
      const nextDelivery = this.pendingDeliveries.get(this.cursor + 1)
      if (nextDelivery) {
        this.pendingDeliveries.delete(nextDelivery.seq)
        const update = applyMatchUpdate(this.match, this.balls, nextDelivery)
        this.match = update.match
        this.balls = update.balls
        this.cursor = nextDelivery.seq
        progressed = true
      }

      const readyLifecycle = [...this.pendingLifecycle.entries()]
        .filter(([, event]) => event.seq <= this.cursor)
        .sort((left, right) => left[1].seq - right[1].seq
          || LIFECYCLE_ORDER[left[1].type] - LIFECYCLE_ORDER[right[1].type])
      for (const [key, event] of readyLifecycle) {
        this.pendingLifecycle.delete(key)
        this.processedLifecycle.add(key)
        const update = applyMatchUpdate(this.match, this.balls, event)
        this.match = update.match
        this.balls = update.balls
        progressed = true
      }
    }

    const pendingSequences = [
      ...this.pendingDeliveries.keys(),
      ...[...this.pendingLifecycle.values()].map((event) => event.seq),
    ]
    return {
      ...this.getSnapshot(),
      needsRecovery: pendingSequences.some((seq) => seq > this.cursor + 1),
      awaitingDelivery: this.pendingLifecycle.size > 0
        && [...this.pendingLifecycle.values()].some((event) => event.seq === this.cursor + 1),
    }
  }

  getSnapshot() {
    return {
      match: this.match,
      balls: this.balls,
      cursor: this.cursor,
    }
  }
}
