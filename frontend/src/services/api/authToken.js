const TOKEN_KEY = 'krikbuzz_auth_token'
const listeners = new Set()

function notify() {
  for (const listener of listeners) {
    listener()
  }
}

export function getAuthToken() {
  try {
    return globalThis.localStorage?.getItem(TOKEN_KEY) || null
  } catch {
    return null
  }
}

export function setAuthToken(token) {
  try {
    if (token) {
      globalThis.localStorage?.setItem(TOKEN_KEY, token)
    } else {
      globalThis.localStorage?.removeItem(TOKEN_KEY)
    }
  } catch {
    // Ignore storage failures in restricted browsing contexts.
  }
  notify()
}

export function clearAuthToken() {
  setAuthToken(null)
}

export function subscribeAuthToken(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}
