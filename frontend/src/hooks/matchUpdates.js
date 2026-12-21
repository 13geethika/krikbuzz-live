export function appendRecentBall(balls, ball, maximum = 50) {
  const uniqueBalls = new Map(balls.map((item) => [item.seq, item]))
  uniqueBalls.set(ball.seq, ball)
  return [...uniqueBalls.values()]
    .sort((left, right) => left.seq - right.seq)
    .slice(-maximum)
}

export function applyMatchUpdate(match, balls, event) {
  let updatedMatch = event.score ? { ...match, ...event.score } : match
  if (event.completedInnings && updatedMatch) {
    const innings = new Map((updatedMatch.innings ?? []).map((item) => [item.innings, item]))
    innings.set(event.completedInnings.innings, event.completedInnings)
    updatedMatch = {
      ...updatedMatch,
      innings: [...innings.values()].sort((left, right) => left.innings - right.innings),
    }
  }

  const updatedBalls = event.type === 'DELIVERY' && event.delivery
    ? appendRecentBall(balls, event.delivery)
    : balls

  return { match: updatedMatch, balls: updatedBalls }
}
