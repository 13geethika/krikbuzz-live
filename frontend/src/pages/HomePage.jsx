import HealthStatus from '../components/HealthStatus.jsx'
import MatchCenter from '../components/MatchCenter.jsx'
import useBackendHealth from '../hooks/useBackendHealth.js'
import useMatchData from '../hooks/useMatchData.js'

const roadmapItems = [
  { number: '01', title: 'Live match centre', status: 'now live' },
  { number: '02', title: 'Fan predictions', status: 'now live' },
  { number: '03', title: 'Match discussion', status: 'now live' },
  { number: '04', title: 'Ask the Match', status: 'now live' },
]

export default function HomePage() {
  const health = useBackendHealth()
  const matchData = useMatchData()

  return (
    <>
      <section className="hero-section">
        <div className="hero-inner">
          <div className="hero-copy">
            <p className="eyebrow hero-eyebrow">
              <span className="eyebrow-line" />
              A new home for cricket
            </p>
            <h1>
              Cricket is better
              <br />
              <span>when we&apos;re</span>
              <br />
              <em>in it together.</em>
            </h1>
            <p className="hero-description">
              The match, the moments, the people who make it matter.
              Krikbuzz Live is building a closer way to follow the game.
            </p>
            <a className="primary-button" href="#vision">
              Get to know us <span aria-hidden="true">↓</span>
            </a>
            <p className="hero-note">
              <span className="note-dot" aria-hidden="true" />
              The live demo match is underway. More is still to come.
            </p>
          </div>
          <div className="hero-art" aria-hidden="true">
            <div className="art-sun" />
            <div className="art-orbit art-orbit--one" />
            <div className="art-orbit art-orbit--two" />
            <div className="art-ground" />
            <div className="art-pitch">
              <span className="pitch-line pitch-line--top" />
              <span className="pitch-line pitch-line--bottom" />
            </div>
            <div className="art-stumps">
              <span /><span /><span />
            </div>
            <span className="art-caption">THE GAME, UP CLOSE</span>
            <span className="art-number">01<span>/03</span></span>
          </div>
          <div className="hero-index" aria-hidden="true">
            <span>01</span>
            <span className="index-rule" />
            <span>03</span>
          </div>
        </div>
      </section>

      <div className="ticker" aria-label="Krikbuzz Live is built for cricket fans">
        <div className="ticker-track">
          {Array.from({ length: 4 }, (_, index) => (
            <span className="ticker-item" key={index}>
              <span aria-hidden="true">✳</span> THE GAME, CLOSER
              <span className="ticker-separator" aria-hidden="true">/</span>
              BUILT FOR EVERY FAN
              <span className="ticker-separator" aria-hidden="true">/</span>
            </span>
          ))}
        </div>
      </div>

      <MatchCenter
        status={matchData.status}
        connectionStatus={matchData.connectionStatus}
        match={matchData.match}
        balls={matchData.balls}
        commentary={matchData.commentary}
        commentaryStatus={matchData.commentaryStatus}
        predictionEvents={matchData.predictionEvents}
        discussionEvents={matchData.discussionEvents}
        error={matchData.error}
        onRetry={matchData.retry}
      />

      <section className="vision-section section-wrap" id="vision">
        <div className="section-kicker">
          <span>01 — The idea</span>
          <span>Cricket is more than a score</span>
        </div>
        <div className="vision-grid">
          <h2>
            Every ball has a story.
            <br />
            <span>We want to tell it together.</span>
          </h2>
          <div className="vision-copy">
            <p>
              Krikbuzz Live is a match-day companion designed around what makes
              cricket special: the details, the debate, and the shared
              anticipation between every delivery.
            </p>
            <p>
              We&apos;re starting with a dependable technical foundation before
              bringing those experiences to life, one thoughtful phase at a
              time.
            </p>
          </div>
        </div>
        <div className="principles-grid">
          <article className="principle-card">
            <span className="principle-number">01</span>
            <h3>Made for the moment</h3>
            <p>Designed to make following a match feel immediate and effortless.</p>
          </article>
          <article className="principle-card">
            <span className="principle-number">02</span>
            <h3>Better, together</h3>
            <p>A future space for fans to share the highs, lows and in-betweens.</p>
          </article>
          <article className="principle-card">
            <span className="principle-number">03</span>
            <h3>Built with care</h3>
            <p>A clear, reliable foundation before the bigger features arrive.</p>
          </article>
        </div>
      </section>

      <section className="connection-section" id="connection">
        <div className="connection-inner">
          <div>
            <p className="eyebrow">A good first over</p>
            <h2>Solid foundations start with a healthy connection.</h2>
            <p className="connection-description">
              This live check confirms whether the Krikbuzz API is reachable.
              It doesn&apos;t represent match data or other features.
            </p>
          </div>
          <HealthStatus
            status={health.status}
            error={health.error}
            onRetry={health.retry}
          />
        </div>
      </section>

      <section className="roadmap-section section-wrap" id="roadmap">
        <div className="section-kicker">
          <span>02 — What&apos;s ahead</span>
          <span>Built one phase at a time</span>
        </div>
        <div className="roadmap-heading">
          <h2>The innings ahead.</h2>
          <p>
            A glimpse of the journey. Some experiences are live; others are
            still planned.
          </p>
        </div>
        <ol className="roadmap-list">
          {roadmapItems.map((item) => (
            <li className="roadmap-item" key={item.number}>
              <span className="roadmap-number">{item.number}</span>
              <span className="roadmap-title">{item.title}</span>
              <span className="roadmap-status">{item.status}</span>
              <span className="roadmap-arrow" aria-hidden="true">↗</span>
            </li>
          ))}
        </ol>
        <p className="roadmap-footnote">
          Ball simulation, key-moment commentary, predictions and Match
          Discussion are active for this demo. Ask the Match answers from
          persisted data; all fan names are local demo identities.
        </p>
      </section>
    </>
  )
}
