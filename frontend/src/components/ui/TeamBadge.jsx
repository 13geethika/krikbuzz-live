function getInitials(name) {
  return (name ?? '')
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('') || '—'
}

export default function TeamBadge({ name, tone = 'home', size = 'regular' }) {
  return (
    <span className={`team-badge team-badge--${tone} team-badge--${size}`} aria-hidden="true">
      {getInitials(name)}
    </span>
  )
}
