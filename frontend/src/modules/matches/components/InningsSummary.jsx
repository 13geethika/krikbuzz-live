import { useState } from 'react'
import EmptyState from '../../../components/ui/EmptyState.jsx'

export default function InningsSummary({ innings }) {
  const [showAllCycles, setShowAllCycles] = useState(false)
  const latestCycle = innings.reduce((max, entry) => Math.max(max, entry.cycleNumber ?? 1), 1)
  const currentCycleInnings = innings.filter((entry) => (entry.cycleNumber ?? 1) === latestCycle)
  const earlierCount = innings.length - currentCycleInnings.length
  const visibleInnings = showAllCycles || earlierCount === 0
    ? innings
    : currentCycleInnings

  return (
    <section className="innings-summary" aria-labelledby="innings-summary-title">
      <div className="section-heading section-heading--compact">
        <div>
          <p className="eyebrow">Scorecard</p>
          <h2 id="innings-summary-title">Innings summary</h2>
        </div>
        {earlierCount > 0 && (
          <button
            type="button"
            className="text-button"
            onClick={() => setShowAllCycles((current) => !current)}
          >
            {showAllCycles ? `Current cycle only` : `Show earlier cycles (${earlierCount})`}
          </button>
        )}
      </div>
      {innings.length === 0 ? (
        <EmptyState
          title="Innings details are unavailable"
          description="Persisted innings summaries will appear here as play progresses."
        />
      ) : (
        <ol className="innings-summary__list">
          {visibleInnings.map((entry, index) => (
            <li className="innings-summary__item" key={entry.id ?? `${entry.cycleNumber ?? 1}-${entry.innings}`}>
              <div className="innings-summary__team">
                <span className="innings-summary__number">
                  C{entry.cycleNumber ?? 1} · {entry.innings ?? index + 1}
                </span>
                <div>
                  <strong>{entry.battingTeam || `Innings ${entry.innings ?? index + 1}`}</strong>
                  <span>{entry.completed ? entry.result || 'Innings complete' : 'In progress'}</span>
                </div>
              </div>
              <div className="innings-summary__score">
                <strong>{entry.runs}/{entry.wickets}</strong>
                <span>{entry.overs} overs</span>
              </div>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
