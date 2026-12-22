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

export async function fetchOpenPrediction(matchId, participantId, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/predictions/open`,
    { params: { participantId }, signal },
  )
  return response.data
}

export async function submitPrediction(matchId, prediction, signal) {
  const response = await apiClient.post(
    `/matches/${encodeURIComponent(matchId)}/predictions`,
    prediction,
    { signal },
  )
  return response.data
}

export async function fetchPredictionResults(matchId, participantId, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/predictions/results`,
    { params: { participantId }, signal },
  )
  return response.data
}

export async function fetchMatchLeaderboard(matchId, limit = 20, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/leaderboard`,
    { params: { limit }, signal },
  )
  return response.data
}

export async function fetchMatchDiscussion(matchId, params = {}, signal) {
  const response = await apiClient.get(
    `/matches/${encodeURIComponent(matchId)}/discussion`,
    { params: { limit: 20, ...params }, signal },
  )
  return response.data
}

export async function postMatchDiscussionMessage(matchId, message, signal) {
  const response = await apiClient.post(
    `/matches/${encodeURIComponent(matchId)}/discussion`,
    message,
    { signal },
  )
  return response.data
}

export async function replyToMatchDiscussionMessage(matchId, messageId, message, signal) {
  const response = await apiClient.post(
    `/matches/${encodeURIComponent(matchId)}/discussion/${messageId}/replies`,
    message,
    { signal },
  )
  return response.data
}

export function connectToMatchUpdates(matchId) {
  const baseUrl = import.meta.env.VITE_WEBSOCKET_BASE_URL || window.location.origin
  const url = new URL(`/ws/matches/${encodeURIComponent(matchId)}`, baseUrl)
  url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
  return new WebSocket(url)
}
