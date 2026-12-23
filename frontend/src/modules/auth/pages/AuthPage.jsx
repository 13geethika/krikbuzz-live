import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import axios from 'axios'
import useAuth from '../hooks/useAuth.js'

function getAuthErrorMessage(error, mode) {
  if (axios.isAxiosError(error)) {
    const serverMessage = error.response?.data?.message
    if (error.response?.status === 401) return 'Invalid email or password.'
    if (error.response?.status === 409) return serverMessage || 'An account with this email already exists.'
    if (error.response?.status === 400) {
      return mode === 'signup'
        ? 'Enter a valid name (2–80 chars), email, and password (8+ chars).'
        : 'Enter a valid email and password.'
    }
    if (serverMessage) return serverMessage
  }
  return 'Authentication is unavailable right now. Please try again.'
}

export default function AuthPage({ mode = 'login' }) {
  const isSignup = mode === 'signup'
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated, login, signup } = useAuth()
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  const redirectTo = location.state?.from || '/matches'

  if (isAuthenticated && !submitting) {
    return <Navigate to={redirectTo} replace />
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError(null)
    if (isSignup && name.trim().length < 2) {
      setError('Display name must be at least 2 characters.')
      return
    }
    if (!email.trim()) {
      setError('Enter your email address.')
      return
    }
    if (isSignup && password.length < 8) {
      setError('Password must be at least 8 characters.')
      return
    }

    setSubmitting(true)
    try {
      if (isSignup) {
        await signup({ name: name.trim(), email: email.trim(), password })
      } else {
        await login({ email: email.trim(), password })
      }
      navigate(redirectTo, { replace: true })
    } catch (authError) {
      setError(getAuthErrorMessage(authError, mode))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-page page-wrap">
      <section className="auth-card surface-card" aria-labelledby="auth-page-title">
        <div className="auth-card__intro">
          <p className="eyebrow">
            <span className="eyebrow__dot" aria-hidden="true" />
            Account access
          </p>
          <h1 id="auth-page-title">
            {isSignup ? 'Create your fan account' : 'Sign in to Krikbuzz Live'}
          </h1>
          <p className="auth-card__description">
            {isSignup
              ? 'Lock over-by-over predictions, climb the leaderboard, ask the AI assistant, and join live match chat.'
              : 'Access your predictions, match chat, and AI match insights. Admin accounts can also trigger live match simulation.'}
          </p>
        </div>

        <div className="auth-switch" role="tablist" aria-label="Authentication mode">
          <Link
            role="tab"
            aria-selected={!isSignup}
            className={`auth-switch__tab ${!isSignup ? 'auth-switch__tab--active' : ''}`}
            to="/login"
            state={location.state}
          >
            Sign in
          </Link>
          <Link
            role="tab"
            aria-selected={isSignup}
            className={`auth-switch__tab ${isSignup ? 'auth-switch__tab--active' : ''}`}
            to="/signup"
            state={location.state}
          >
            Create account
          </Link>
        </div>

        {error && (
          <p className="auth-error" role="alert">{error}</p>
        )}

        <form className="auth-form" onSubmit={handleSubmit} noValidate>
          {isSignup && (
            <label className="auth-field">
              <span>Display name</span>
              <input
                type="text"
                name="name"
                autoComplete="name"
                value={name}
                minLength={2}
                maxLength={80}
                placeholder="e.g. Aarav Sharma"
                onChange={(event) => setName(event.target.value)}
                required
              />
            </label>
          )}
          <label className="auth-field">
            <span>Email address</span>
            <input
              type="email"
              name="email"
              autoComplete="email"
              value={email}
              maxLength={255}
              placeholder="you@example.com"
              onChange={(event) => setEmail(event.target.value)}
              required
            />
          </label>
          <label className="auth-field">
            <span>Password</span>
            <input
              type="password"
              name="password"
              autoComplete={isSignup ? 'new-password' : 'current-password'}
              value={password}
              minLength={isSignup ? 8 : 1}
              maxLength={128}
              placeholder={isSignup ? 'At least 8 characters' : 'Your password'}
              onChange={(event) => setPassword(event.target.value)}
              required
            />
          </label>
          <button
            className="button button--accent auth-form__submit"
            type="submit"
            disabled={submitting}
          >
            {submitting
              ? isSignup ? 'Creating account…' : 'Signing in…'
              : isSignup ? 'Create fan account' : 'Sign in'}
          </button>
        </form>

        <p className="auth-card__footer">
          {isSignup ? (
            <>
              Already have an account?{' '}
              <Link className="text-link" to="/login" state={location.state}>Sign in</Link>
            </>
          ) : (
            <>
              New to Krikbuzz Live?{' '}
              <Link className="text-link" to="/signup" state={location.state}>Create an account</Link>
            </>
          )}
        </p>
        {isSignup && (
          <p className="auth-card__note">
            New accounts are created with the <strong>fan</strong> role. Admin access is provisioned on the server.
          </p>
        )}
      </section>
    </div>
  )
}
