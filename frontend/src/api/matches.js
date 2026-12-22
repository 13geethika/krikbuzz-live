import apiClient from './client.js'

export async function fetchMatches(signal) {
  const response = await apiClient.get('/matches', { signal })
  return response.data
}

export async function fetchMatchBalls(matchId, cursor = 0, limit = 20, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/balls`,
    { params: { cursor, limit }, signal },
  )
  return response.data
}

export async function fetchMatchCommentary(matchId, limit = 20, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/commentary`,
    { params: { limit }, signal },
  )
  return response.data
}

export async function askMatch(matchId, question, signal) {
  const response = await apiClient.post(
    `/matches/${encodeURIComponent(matchId)}/ask`,
    { question },
    { signal, timeout: 12000 },
  )
  return response.data
}

export function connectToMatchUpdates(matchId) {
  const baseUrl = import.meta.env.VITE_WEBSOCKET_BASE_URL || window.location.origin
  const url = new URL(`/ws/matches/${encodeURIComponent(matchId)}`, baseUrl)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return new WebSocket(url)
}
