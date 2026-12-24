import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import axios from 'axios'
import {
  validateEmail,
  validateName,
  validatePassword,
} from '../../../utils/validation.js'
import useAuth from '../hooks/useAuth.js'

function getAuthErrorMessage(error, mode) {
  if (axios.isAxiosError(error)) {
    const serverMessage = error.response?.data?.message
    if (error.response?.status === 401) return 'Invalid email or password.'
    if (error.response?.status === 409) return serverMessage || 'An account with this email already exists.'
    if (error.response?.status === 400) {
      return mode === 'signup'
        ? 'Enter a valid name (2–80 chars), email, and password (8–72 bytes).'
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
  const [touched, setTouched] = useState({})
  const [fieldErrors, setFieldErrors] = useState({})
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  const redirectTo = location.state?.from || '/'

  if (isAuthenticated && !submitting) {
    return <Navigate to={redirectTo} replace />
  }

  const validateField = (field, value) => {
    if (field === 'name') return isSignup ? validateName(value) : null
    if (field === 'email') return validateEmail(value)
    if (field === 'password') return validatePassword(value, { isSignup })
    return null
  }

  const handleFieldChange = (field, value, setter) => {
    setter(value)
    setError(null)
    if (touched[field]) {
      setFieldErrors((current) => ({ ...current, [field]: validateField(field, value) }))
    }
  }

  const handleBlur = (field, value) => {
    setTouched((current) => ({ ...current, [field]: true }))
    setFieldErrors((current) => ({ ...current, [field]: validateField(field, value) }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError(null)
    const nextErrors = {
      ...(isSignup ? { name: validateName(name) } : {}),
      email: validateEmail(email),
      password: validatePassword(password, { isSignup }),
    }
    setTouched({ name: isSignup, email: true, password: true })
    setFieldErrors(nextErrors)
    if (Object.values(nextErrors).some(Boolean)) {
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
            <div className="auth-field">
              <label htmlFor="auth-name-input">Display name</label>
              <input
                id="auth-name-input"
                type="text"
                name="name"
                autoComplete="name"
                value={name}
                minLength={2}
                maxLength={80}
                placeholder="e.g. Aarav Sharma"
                aria-invalid={Boolean(fieldErrors.name)}
                aria-describedby={fieldErrors.name ? 'auth-name-error' : undefined}
                onChange={(event) => handleFieldChange('name', event.target.value, setName)}
                onBlur={(event) => handleBlur('name', event.target.value)}
                required
              />
              {fieldErrors.name && (
                <span className="field-error" id="auth-name-error" role="alert">{fieldErrors.name}</span>
              )}
            </div>
          )}
          <div className="auth-field">
            <label htmlFor="auth-email-input">Email address</label>
            <input
              id="auth-email-input"
              type="email"
              name="email"
              autoComplete="email"
              value={email}
              maxLength={255}
              placeholder="you@example.com"
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={fieldErrors.email ? 'auth-email-error' : undefined}
              onChange={(event) => handleFieldChange('email', event.target.value, setEmail)}
              onBlur={(event) => handleBlur('email', event.target.value)}
              required
            />
            {fieldErrors.email && (
              <span className="field-error" id="auth-email-error" role="alert">{fieldErrors.email}</span>
            )}
          </div>
          <div className="auth-field">
            <label htmlFor="auth-password-input">Password</label>
            <input
              id="auth-password-input"
              type="password"
              name="password"
              autoComplete={isSignup ? 'new-password' : 'current-password'}
              value={password}
              minLength={isSignup ? 8 : 1}
              maxLength={72}
              placeholder={isSignup ? '8–72 characters' : 'Your password'}
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={fieldErrors.password ? 'auth-password-error' : isSignup ? 'auth-password-hint' : undefined}
              onChange={(event) => handleFieldChange('password', event.target.value, setPassword)}
              onBlur={(event) => handleBlur('password', event.target.value)}
              required
            />
            {isSignup && !fieldErrors.password && (
              <span className="field-hint" id="auth-password-hint">Use 8 to 72 bytes.</span>
            )}
            {fieldErrors.password && (
              <span className="field-error" id="auth-password-error" role="alert">{fieldErrors.password}</span>
            )}
          </div>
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
