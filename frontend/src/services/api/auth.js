import apiClient from './client.js'

export async function signupAccount({ name, email, password }, signal) {
  const response = await apiClient.post(
    '/auth/signup',
    { name, email, password },
    { signal },
  )
  return response.data
}

export async function loginAccount({ email, password }, signal) {
  const response = await apiClient.post(
    '/auth/login',
    { email, password },
    { signal },
  )
  return response.data
}

export async function fetchCurrentUser(signal) {
  const response = await apiClient.get('/auth/me', { signal })
  return response.data
}
