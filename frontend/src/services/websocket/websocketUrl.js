export function buildMatchWebSocketUrl(matchId, baseUrl) {
  const url = new URL(`/ws/matches/${encodeURIComponent(matchId)}`, baseUrl)

  if (url.protocol === 'https:') {
    url.protocol = 'wss:'
  } else if (url.protocol === 'http:') {
    url.protocol = 'ws:'
  } else if (url.protocol !== 'ws:' && url.protocol !== 'wss:') {
    throw new TypeError('WebSocket base URL must use http, https, ws, or wss')
  }

  return url.toString()
}
