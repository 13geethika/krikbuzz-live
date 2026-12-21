export default function HealthStatus({ status, error, onRetry }) {
  const isOnline = status === 'online'
  const isChecking = status === 'checking'
  const label = isOnline ? 'Connected' : isChecking ? 'Checking' : 'Unavailable'

  return (
    <section
      className={`health-card health-card--${status}`}
      aria-live="polite"
      aria-labelledby="health-title"
    >
      <div className="health-heading">
        <div className="health-icon" aria-hidden="true">
          <span />
        </div>
        <div>
          <p className="eyebrow">System check</p>
          <h2 id="health-title">Backend connection</h2>
        </div>
        <span className={`health-badge health-badge--${status}`}>
          {isChecking && <span className="loading-dot" aria-hidden="true" />}
          {label}
        </span>
      </div>
      <p className="health-message">
        {isOnline
          ? 'The Krikbuzz Live API is responding and ready for the next phase.'
          : isChecking
            ? 'Checking whether the API is available…'
            : error}
      </p>
      {status === 'offline' && (
        <button className="retry-button" type="button" onClick={onRetry}>
          Try again <span aria-hidden="true">↻</span>
        </button>
      )}
    </section>
  )
}
