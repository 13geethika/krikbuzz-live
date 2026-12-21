import apiClient from './client.js'

export async function fetchMatches(signal) {
  const response = await apiClient.get('/matches', { signal })
  return response.data
}

export async function fetchMatchBalls(matchId, since = 0, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/balls`,
    { params: { since }, signal },
  )
  return response.data
}
