import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <section className="not-found-page">
      <p className="eyebrow">404 · Ball out of play</p>
      <h1>We can&apos;t find that part of the scorebook.</h1>
      <p>The address may be outdated, or this match may no longer be available.</p>
      <Link className="button button--primary" to="/">
        Return to the dashboard
      </Link>
    </section>
  )
}
