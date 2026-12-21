import { Link } from 'react-router-dom'

export default function NotFoundPage() {
  return (
    <section className="not-found section-wrap">
      <p className="eyebrow">Out of play</p>
      <h1>That page isn&apos;t in the scorebook.</h1>
      <p>The address may be off. Head back to the Krikbuzz Live home page.</p>
      <Link className="primary-button" to="/">
        Back to home <span aria-hidden="true">↗</span>
      </Link>
    </section>
  )
}
