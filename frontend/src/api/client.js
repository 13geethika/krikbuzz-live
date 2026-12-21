import axios from 'axios'

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '')

const apiClient = axios.create({
  baseURL: apiBaseUrl,
  timeout: 5000,
  headers: {
    Accept: 'application/json',
  },
})

export default apiClient
