import EmptyState from '../../../components/ui/EmptyState.jsx'
import { deliveryMark, describeDelivery } from '../../../utils/score.js'

export default function RecentDeliveries({ balls }) {
  return (
    <section className="recent-deliveries" aria-labelledby="recent-deliveries-title">
      <div className="section-heading section-heading--compact">
        <div>
          <p className="eyebrow">At the crease</p>
          <h2 id="recent-deliveries-title">Recent deliveries</h2>
        </div>
        <span className="section-heading__count">Latest {balls.length}</span>
      </div>
      {balls.length === 0 ? (
        <EmptyState
          title="No deliveries yet"
          description="Ball-by-ball updates will appear here when the match is underway."
        />
      ) : (
        <ol className="delivery-timeline" aria-label="Recent deliveries, newest first">
          {balls.slice().reverse().map((ball) => (
            <li
              className={`delivery-timeline__item${ball.wicket ? ' delivery-timeline__item--wicket' : ''}`}
              key={ball.seq}
              title={describeDelivery(ball)}
            >
              <span className="delivery-timeline__over">
                {ball.overNumber}.{ball.ballNumber}
                {(ball.cycleNumber ?? 1) > 1 && <small> · C{ball.cycleNumber}</small>}
              </span>
              <span className="delivery-timeline__mark">{deliveryMark(ball)}</span>
              <span className="visually-hidden">{describeDelivery(ball)}</span>
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
