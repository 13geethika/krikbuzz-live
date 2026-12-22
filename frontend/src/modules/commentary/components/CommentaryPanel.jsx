function deliveryContext(item) {
  return `Innings ${item.innings} · ${item.overNumber}.${item.ballNumber}`
}

export default function CommentaryPanel({ status, entries, onRetry }) {
  return (
    <section className="commentary-panel" aria-labelledby="commentary-title">
      <div className="ball-history-heading">
        <h4 id="commentary-title">Match commentary</h4>
        <span>Key moments</span>
      </div>

      {status === 'loading' && entries.length === 0 && (
        <p className="commentary-state" role="status">Loading commentary…</p>
      )}

      {status === 'unavailable' && entries.length === 0 && (
        <div className="commentary-unavailable" role="status">
          <p>Commentary is unavailable right now.</p>
          <button className="retry-button" type="button" onClick={onRetry}>Retry</button>
        </div>
      )}

      {status === 'ready' && entries.length === 0 && (
        <p className="commentary-state">No key moments have been recorded yet.</p>
      )}

      {entries.length > 0 && (
        <ol className="commentary-list" aria-label="Newest match commentary">
          {entries.map((item) => (
            <li
              className="commentary-item"
              key={`${item.matchId}-${item.deliverySeq}-${item.eventType}`}
            >
              <div className="commentary-item-meta">
                <span>{deliveryContext(item)}</span>
                <span>{item.batsman} · {item.bowler}</span>
              </div>
              <p>{item.text}</p>
              <span className="commentary-source">
                {item.source === 'GEMINI' ? 'Gemini assisted' : 'Verified-data fallback'}
              </span>
            </li>
          ))}
        </ol>
      )}

      {status === 'unavailable' && entries.length > 0 && (
        <p className="commentary-unavailable-note" role="status">
          Could not refresh commentary. Showing the latest received entries.
        </p>
      )}
    </section>
  )
}
