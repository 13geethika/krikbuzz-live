import { Link } from 'react-router-dom'

const highlights = [
  {
    number: '01',
    title: 'Ball-by-ball live scoreboard',
    detail: 'Sub-second score updates with automatic catch-up so you never miss a delivery.',
  },
  {
    number: '02',
    title: 'Over predictions & leaderboard',
    detail: 'Pick the next over run bucket before it begins and climb the match rankings.',
  },
  {
    number: '03',
    title: 'AI commentary & Ask the Match',
    detail: 'Instant delivery commentary and grounded Q&A built strictly from match data.',
  },
  {
    number: '04',
    title: 'Moderated live fan chat',
    detail: 'Realtime match conversation with rate limiting and AI abuse moderation.',
  },
]

export default function LandingPage() {
  return (
    <div className="landing-page page-wrap">
      <section className="landing-hero" aria-labelledby="landing-title">
        <div className="landing-hero__copy">
          <p className="eyebrow">
            <span className="eyebrow__dot" aria-hidden="true" />
            Real-time cricket match centre
          </p>
          <h1 id="landing-title">
            Cricket is more than a score.
            <span>Stay for every over.</span>
          </h1>
          <p className="landing-hero__description">
            Follow live ball-by-ball updates, predict the next over, ask AI about the match,
            and chat with fans in real time. Sign in or create a free fan account to enter.
          </p>
          <div className="landing-hero__actions">
            <Link className="button button--accent" to="/signup">
              Create fan account <span aria-hidden="true">→</span>
            </Link>
            <Link className="button button--quiet" to="/login">
              Sign in
            </Link>
          </div>
        </div>
      </section>

      <section className="home-experience" aria-labelledby="landing-features-title">
        <div className="home-experience__intro">
          <p className="eyebrow">Inside the match centre</p>
          <h2 id="landing-features-title">Everything a fan keeps open on match day.</h2>
          <p>
            Create an account to unlock predictions, live discussion, and AI match insights.
          </p>
        </div>
        <div className="experience-links">
          {highlights.map((item) => (
            <div className="experience-link" key={item.number}>
              <span className="experience-link__number">{item.number}</span>
              <span className="experience-link__copy">
                <strong>{item.title}</strong>
                <span>{item.detail}</span>
              </span>
              <span className="experience-link__arrow" aria-hidden="true">•</span>
            </div>
          ))}
        </div>
      </section>
    </div>
  )
}
