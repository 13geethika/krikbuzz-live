import { useState } from 'react'
import axios from 'axios'
import { simulateNextDelivery } from '../../../services/api/matches.js'
import useAuth from '../../auth/hooks/useAuth.js'

function formatBallSummary(ball) {
  const overLabel = `${ball.overNumber}.${ball.ballNumber}`
  if (ball.wicket) return `${overLabel} — WICKET (${ball.wicketType || 'OUT'})`
  if (ball.extraType && ball.extraType !== 'NONE') {
    return `${overLabel} — ${ball.totalRuns} (${ball.extraType})`
  }
  return `${overLabel} — ${ball.runs} ${ball.runs === 1 ? 'run' : 'runs'}`
}

export default function AdminMatchControls({ match, onSimulated }) {
  const { isAdmin } = useAuth()
  const [simulating, setSimulating] = useState(false)
  const [statusMessage, setStatusMessage] = useState(null)
  const [error, setError] = useState(null)

  if (!isAdmin) {
    return null
  }

  const isLive = match.status === 'LIVE'

  const handleSimulate = async () => {
    if (!isLive || simulating) return
    setSimulating(true)
    setError(null)
    setStatusMessage(null)
    try {
      const ball = await simulateNextDelivery(match.id)
      setStatusMessage(`Simulated ${formatBallSummary(ball)}`)
      onSimulated?.()
    } catch (simulateError) {
      if (axios.isAxiosError(simulateError)) {
        if (simulateError.response?.status === 403) {
          setError('Admin role required to simulate deliveries.')
        } else if (simulateError.response?.status === 401) {
          setError('Please sign in again as an admin.')
        } else {
          setError(simulateError.response?.data?.message || 'Could not simulate delivery.')
        }
      } else {
        setError('Could not simulate delivery.')
      }
    } finally {
      setSimulating(false)
    }
  }

  return (
    <section className="admin-panel" aria-labelledby="admin-controls-title">
      <div className="admin-panel__heading">
        <div>
          <p className="eyebrow">Admin controls</p>
          <h2 id="admin-controls-title">Match simulation</h2>
        </div>
        <span className="role-badge role-badge--admin">admin</span>
      </div>
      <p className="admin-panel__description">
        Trigger the next ball for this match. This endpoint is enforced server-side for admin accounts only.
      </p>
      <button
        type="button"
        className="button button--accent"
        disabled={!isLive || simulating}
        onClick={() => void handleSimulate()}
      >
        {simulating ? 'Simulating…' : isLive ? 'Simulate next delivery' : 'Match not live'}
      </button>
      {statusMessage && <p className="admin-panel__status" role="status">{statusMessage}</p>}
      {error && <p className="admin-panel__error" role="alert">{error}</p>}
    </section>
  )
}
