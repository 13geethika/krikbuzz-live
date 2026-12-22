const statusLabels = {
  LIVE: 'Live',
  COMPLETED: 'Full time',
  ARCHIVED: 'Archived',
  UPCOMING: 'Upcoming',
  SCHEDULED: 'Scheduled',
  FIXTURE: 'Scheduled',
}

export default function MatchStatus({ status }) {
  const tone = status === 'LIVE'
    ? 'live'
    : status === 'COMPLETED'
      ? 'complete'
      : status === 'UPCOMING' || status === 'SCHEDULED' || status === 'FIXTURE'
        ? 'upcoming'
        : 'muted'
  return (
    <span className={`match-status match-status--${tone}`}>
      {status === 'LIVE' && <span className="match-status__pulse" aria-hidden="true" />}
      {statusLabels[status] ?? status ?? 'Status unavailable'}
    </span>
  )
}
