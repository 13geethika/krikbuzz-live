export function buildMatchWebSocketUrl(matchId, baseUrl, since = 0) {
  const url = new URL('/ws', baseUrl)

  if (url.protocol === 'https:') {
    url.protocol = 'wss:'
  } else if (url.protocol === 'http:') {
    url.protocol = 'ws:'
  } else if (url.protocol !== 'ws:' && url.protocol !== 'wss:') {
    throw new TypeError('WebSocket base URL must use http, https, ws, or wss')
  }

  url.searchParams.set('matchId', matchId)
  url.searchParams.set('since', String(since))
  return url.toString()
}
