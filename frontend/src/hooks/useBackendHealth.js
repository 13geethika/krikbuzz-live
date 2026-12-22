import { useCallback, useEffect, useState } from 'react'
import axios from 'axios'
import { fetchHealth } from '../services/api/health.js'

function getErrorMessage(error) {
  if (axios.isAxiosError(error)) {
    if (error.response) {
      return `The backend returned HTTP ${error.response.status}.`
    }

    if (error.code === 'ECONNABORTED') {
      return 'The backend did not respond within 5 seconds.'
    }

    return 'Could not reach the backend. Check that it is running.'
  }

  return error instanceof Error
    ? error.message
    : 'An unexpected error occurred while checking the backend.'
}

export default function useBackendHealth() {
  const [state, setState] = useState({ status: 'checking', error: null })

  const loadHealth = useCallback(async (signal) => {
    try {
      const health = await fetchHealth(signal)
      if (signal?.aborted) return

      if (health?.status !== 'ok') {
        throw new Error('The health endpoint returned an unexpected response.')
      }

      setState({ status: 'online', error: null })
    } catch (error) {
      if (signal?.aborted) return
      setState({ status: 'offline', error: getErrorMessage(error) })
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    Promise.resolve().then(() => loadHealth(controller.signal))
    return () => controller.abort()
  }, [loadHealth])

  const retry = useCallback(() => {
    setState({ status: 'checking', error: null })
    loadHealth()
  }, [loadHealth])

  return { ...state, retry }
}
