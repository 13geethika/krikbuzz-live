import { buildMatchWebSocketUrl } from './websocketUrl.js'

export function connectToMatchUpdates(matchId, since = 0) {
  const baseUrl = import.meta.env.VITE_WEBSOCKET_BASE_URL || window.location.origin
  return new WebSocket(buildMatchWebSocketUrl(matchId, baseUrl, since))
}
