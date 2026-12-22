export function formatRunRate(value) {
  if (value === null || value === undefined || value === '') return '—'
  const rate = Number(value)
  return Number.isFinite(rate) ? rate.toFixed(2) : '—'
}

export function getRequiredRunRate(match) {
  if (match?.status !== 'LIVE') return null
  if (
    match.targetRuns == null
    || match.totalRuns == null
    || match.oversLimit == null
    || match.legalBalls == null
  ) return null
  const targetRuns = Number(match.targetRuns)
  const totalRuns = Number(match.totalRuns)
  const oversLimit = Number(match.oversLimit)
  const legalBalls = Number(match.legalBalls)
  if (![targetRuns, totalRuns, oversLimit, legalBalls].every(Number.isFinite)) return null

  const runsRequired = Math.max(0, targetRuns - totalRuns)
  const ballsRemaining = Math.max(0, (oversLimit * 6) - legalBalls)
  if (ballsRemaining === 0) return runsRequired === 0 ? 0 : null
  return (runsRequired * 6) / ballsRemaining
}

export function describeDelivery(ball) {
  const runsLabel = ball.totalRuns === 1 ? '1 run' : `${ball.totalRuns} runs`
  if (ball.wicket) return ball.wicketType ? `Wicket · ${ball.wicketType.toLowerCase()}` : 'Wicket'
  if (ball.extraType === 'WIDE') return `Wide · ${runsLabel}`
  if (ball.extraType === 'NO_BALL') return `No-ball · ${runsLabel}`
  if (ball.extraType === 'BYE') return `Bye · ${runsLabel}`
  if (ball.extraType === 'LEG_BYE') return `Leg-bye · ${runsLabel}`
  if (ball.runs === 0) return 'Dot ball'
  return ball.totalRuns === 1 ? 'Single' : runsLabel
}

export function deliveryMark(ball) {
  if (ball.wicket) return 'W'
  const noExtras = !ball.extraType || ball.extraType === 'NONE'
  if (noExtras && ball.runs === 4) return '4'
  if (noExtras && ball.runs === 6) return '6'
  if (ball.extraType === 'WIDE') return 'Wd'
  if (ball.extraType === 'NO_BALL') return 'Nb'
  return String(ball.totalRuns)
}
