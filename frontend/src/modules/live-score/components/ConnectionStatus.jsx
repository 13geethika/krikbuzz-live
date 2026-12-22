export default function ConnectionStatus({ status }) {
  const connected = status === 'connected'
  const label = connected
    ? status === 'catching-up'
      ? 'Catching up on missed deliveries'
      : 'Live updates connected'
    : status === 'reconnecting'
      ? 'Reconnecting to live updates'
      : 'Connecting to live updates'

  return (
    <span
      className={`connection-indicator connection-indicator--${status || 'connecting'}`}
      role="status"
    >
      <span aria-hidden="true" />
      {label}
    </span>
  )
}
