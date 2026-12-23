import axios from 'axios'
import { clearAuthToken, getAuthToken } from './authToken.js'

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '')

const apiClient = axios.create({
  baseURL: apiBaseUrl,
  timeout: 5000,
  headers: {
    Accept: 'application/json',
  },
})

apiClient.interceptors.request.use((config) => {
  const token = getAuthToken()
  if (token) {
    config.headers = config.headers ?? {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const requestUrl = String(error?.config?.url || '')
    const isAuthAttempt = requestUrl.includes('/auth/login') || requestUrl.includes('/auth/signup')
    if (error?.response?.status === 401 && !isAuthAttempt && getAuthToken()) {
      clearAuthToken()
    }
    return Promise.reject(error)
  },
)

export default apiClient
