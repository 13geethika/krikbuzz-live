import { Link, useParams, useSearchParams } from 'react-router-dom'
import AppErrorBoundary from '../../../app/boundaries/AppErrorBoundary.jsx'
import EmptyState from '../../../components/ui/EmptyState.jsx'
import ErrorState from '../../../components/ui/ErrorState.jsx'
import PageHeader from '../../../components/ui/PageHeader.jsx'
import { ScoreboardSkeleton } from '../../../components/ui/Skeleton.jsx'
import Tabs from '../../../components/ui/Tabs.jsx'
import AskMatchPanel from '../../ask-match/components/AskMatchPanel.jsx'
import CommentaryPanel from '../../commentary/components/CommentaryPanel.jsx'
import MatchDiscussionPanel from '../../discussions/components/MatchDiscussionPanel.jsx'
import FanPredictionsPanel from '../../predictions/components/FanPredictionsPanel.jsx'
import useMatchData from '../../live-score/hooks/useMatchData.js'
import RecentDeliveries from '../../live-score/components/RecentDeliveries.jsx'
import Scoreboard from '../../live-score/components/Scoreboard.jsx'
import AdminMatchControls from '../components/AdminMatchControls.jsx'
import InningsSummary from '../components/InningsSummary.jsx'

const tabDefinitions = [
  { id: 'scorecard', label: 'Scorecard' },
  { id: 'commentary', label: 'Commentary' },
  { id: 'ask', label: 'Ask the Match' },
  { id: 'predictions', label: 'Predictions' },
  { id: 'discussion', label: 'Discussion' },
]

export default function MatchPage() {
  const { matchId } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const data = useMatchData(matchId)
  const requestedTab = searchParams.get('tab')
  const activeTab = tabDefinitions.some((tab) => tab.id === requestedTab)
    ? requestedTab
    : 'scorecard'

  const selectTab = (tab) => {
    const next = new URLSearchParams(searchParams)
    next.set('tab', tab)
    setSearchParams(next, { replace: true })
  }

  if (data.status === 'loading' && !data.match) {
    return (
      <div className="match-page page-wrap">
        <PageHeader eyebrow="Match centre" title="Loading match" />
        <ScoreboardSkeleton />
      </div>
    )
  }

  if (data.status === 'not-found') {
    return (
      <div className="match-page page-wrap">
        <PageHeader eyebrow="Match centre" title="Match unavailable" />
        <EmptyState
          title="This match is not in the current API response"
          description="Check the match link or return to the match list."
          action={<Link className="button button--accent" to="/matches">Browse matches</Link>}
        />
      </div>
    )
  }

  if (!data.match && data.status === 'error') {
    return (
      <div className="match-page page-wrap">
        <PageHeader eyebrow="Match centre" title="Could not load this match" />
        <ErrorState title="Match data is unavailable" description={data.error} onRetry={data.retry} />
      </div>
    )
  }

  if (!data.match) {
    return (
      <div className="match-page page-wrap">
        <PageHeader eyebrow="Match centre" title="Match unavailable" />
        <EmptyState
          title="No match data"
          description="This match is not available in the current API response."
          action={<Link className="button button--accent" to="/matches">Browse matches</Link>}
        />
      </div>
    )
  }

  return (
    <div className="match-page page-wrap">
      <div className="match-page__back">
        <Link className="text-link" to="/matches">← All matches</Link>
      </div>
      <Scoreboard
        match={data.match}
        connectionStatus={data.connectionStatus}
        syncStatus={data.syncStatus}
      />
      {data.status === 'error' && (
        <p className="inline-notice" role="status">
          The latest update could not be recovered. Showing the most recent saved score.{' '}
          <button type="button" className="text-button" onClick={data.retry}>Retry</button>
        </p>
      )}
      <div className="match-page__layout">
        <div className="match-page__primary">
          <Tabs tabs={tabDefinitions} value={activeTab} onChange={selectTab} />
          <div
            className="match-tab-panel"
            id={`${activeTab}-panel`}
            role="tabpanel"
            aria-labelledby={`${activeTab}-tab`}
            tabIndex={0}
          >
            <AppErrorBoundary key={`scorecard-${matchId}`}>
              <div hidden={activeTab !== 'scorecard'}>
                <InningsSummary innings={data.match.innings ?? []} />
              </div>
            </AppErrorBoundary>
            <AppErrorBoundary key={`commentary-${matchId}`}>
              <div hidden={activeTab !== 'commentary'}>
                <CommentaryPanel
                  status={data.commentaryStatus}
                  entries={data.commentary}
                  onRetry={data.retry}
                />
              </div>
            </AppErrorBoundary>
            <AppErrorBoundary key={`ask-${matchId}`}>
              <div hidden={activeTab !== 'ask'}>
                <AskMatchPanel matchId={matchId} />
              </div>
            </AppErrorBoundary>
            <AppErrorBoundary key={`predictions-${matchId}`}>
              <div hidden={activeTab !== 'predictions'}>
                <FanPredictionsPanel
                  match={data.match}
                  connectionStatus={data.connectionStatus}
                  predictionEvents={data.predictionEvents}
                  enabled={activeTab === 'predictions'}
                />
              </div>
            </AppErrorBoundary>
            <AppErrorBoundary key={`discussion-${matchId}`}>
              <div hidden={activeTab !== 'discussion'}>
                <MatchDiscussionPanel
                  matchId={matchId}
                  connectionStatus={data.connectionStatus}
                  discussionEvents={data.discussionEvents}
                  enabled={activeTab === 'discussion'}
                />
              </div>
            </AppErrorBoundary>
          </div>
        </div>
        <aside className="match-page__sidebar" aria-label="Recent match activity">
          <AdminMatchControls match={data.match} onSimulated={data.retry} />
          <RecentDeliveries balls={data.balls} />
          <div className="match-meta-panel">
            <p className="eyebrow">Match information</p>
            <h2>Match details</h2>
            <dl>
              <div><dt>Status</dt><dd>{data.match.status || '—'}</dd></div>
              <div><dt>Recorded overs</dt><dd>{data.match.overs ?? '—'}</dd></div>
              <div><dt>Configured limit</dt><dd>{data.match.oversLimit ? `${data.match.oversLimit} overs` : '—'}</dd></div>
              <div><dt>Match ID</dt><dd>{data.match.id}</dd></div>
            </dl>
            {data.match.result && <p className="match-meta-panel__result">{data.match.result}</p>}
          </div>
        </aside>
      </div>
    </div>
  )
}
