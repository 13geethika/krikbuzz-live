import { buildMatchWebSocketUrl } from './websocketUrl.js'

export function connectToMatchUpdates(matchId) {
  const baseUrl = import.meta.env.VITE_WEBSOCKET_BASE_URL || window.location.origin
  return new WebSocket(buildMatchWebSocketUrl(matchId, baseUrl))
}
