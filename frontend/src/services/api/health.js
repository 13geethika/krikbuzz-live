import apiClient from './client.js'

export async function fetchHealth(signal) {
  const response = await apiClient.get('/health', { signal })
  return response.data
}
