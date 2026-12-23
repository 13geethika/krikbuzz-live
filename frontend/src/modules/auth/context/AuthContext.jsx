import { useCallback, useEffect, useMemo, useState } from 'react'
import { fetchCurrentUser, loginAccount, signupAccount } from '../../../services/api/auth.js'
import {
  clearAuthToken,
  getAuthToken,
  setAuthToken,
  subscribeAuthToken,
} from '../../../services/api/authToken.js'
import { AuthContext } from './authContextValue.js'

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => getAuthToken())
  const [user, setUser] = useState(null)
  const [resolvedToken, setResolvedToken] = useState(null)

  useEffect(() => subscribeAuthToken(() => {
    const nextToken = getAuthToken()
    setToken(nextToken)
    if (!nextToken) {
      setUser(null)
      setResolvedToken(null)
    }
  }), [])

  useEffect(() => {
    if (!token || resolvedToken === token) {
      return undefined
    }
    const controller = new AbortController()
    fetchCurrentUser(controller.signal)
      .then((currentUser) => {
        if (!controller.signal.aborted) {
          setUser(currentUser)
          setResolvedToken(token)
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          clearAuthToken()
          setUser(null)
          setResolvedToken(null)
        }
      })
    return () => controller.abort()
  }, [resolvedToken, token])

  const login = useCallback(async (credentials) => {
    const result = await loginAccount(credentials)
    setAuthToken(result.token)
    setUser(result.user)
    setResolvedToken(result.token)
    return result.user
  }, [])

  const signup = useCallback(async (details) => {
    const result = await signupAccount(details)
    setAuthToken(result.token)
    setUser(result.user)
    setResolvedToken(result.token)
    return result.user
  }, [])

  const logout = useCallback(() => {
    clearAuthToken()
    setUser(null)
    setResolvedToken(null)
  }, [])

  const loading = Boolean(token && resolvedToken !== token)

  const value = useMemo(() => ({
    user: token ? user : null,
    token,
    loading,
    isAuthenticated: Boolean(user && token),
    isAdmin: Boolean(user && token && user.role === 'admin'),
    login,
    signup,
    logout,
  }), [loading, login, logout, signup, token, user])

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  )
}
