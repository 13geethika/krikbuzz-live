import { lazy } from 'react'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import {
  createMemoryRouter,
  MemoryRouter,
  RouterProvider,
} from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AppErrorBoundary from '../src/app/boundaries/AppErrorBoundary.jsx'
import LazyRoute from '../src/app/boundaries/LazyRoute.jsx'
import SiteHeader from '../src/components/navigation/SiteHeader.jsx'
import NotFoundPage from '../src/app/pages/NotFoundPage.jsx'
import MatchCard from '../src/modules/matches/components/MatchCard.jsx'
import InningsSummary from '../src/modules/matches/components/InningsSummary.jsx'
import MatchPage from '../src/modules/matches/pages/MatchPage.jsx'
import HomePage from '../src/modules/home/pages/HomePage.jsx'
import RecentDeliveries from '../src/modules/live-score/components/RecentDeliveries.jsx'
import Scoreboard from '../src/modules/live-score/components/Scoreboard.jsx'
import useBackendHealth from '../src/hooks/useBackendHealth.js'
import useMatchData from '../src/modules/live-score/hooks/useMatchData.js'
import FanPredictionsPanel from '../src/modules/predictions/components/FanPredictionsPanel.jsx'
import useFanPredictions from '../src/modules/predictions/hooks/useFanPredictions.js'
import { AuthContext } from '../src/modules/auth/context/authContextValue.js'
import RequireAuth from '../src/modules/auth/components/RequireAuth.jsx'
import AdminMatchControls from '../src/modules/matches/components/AdminMatchControls.jsx'
import AuthPage from '../src/modules/auth/pages/AuthPage.jsx'
import HomeEntry from '../src/modules/home/pages/HomeEntry.jsx'

vi.mock('../src/hooks/useBackendHealth.js', () => ({ default: vi.fn() }))
vi.mock('../src/modules/live-score/hooks/useMatchData.js', () => ({ default: vi.fn() }))
vi.mock('../src/modules/ask-match/components/AskMatchPanel.jsx', () => ({
  default: () => <div>Ask panel test content</div>,
}))
vi.mock('../src/modules/commentary/components/CommentaryPanel.jsx', () => ({
  default: () => <div>Commentary test content</div>,
}))
vi.mock('../src/modules/discussions/components/MatchDiscussionPanel.jsx', () => ({
  default: () => <div>Discussion test content</div>,
}))
vi.mock('../src/modules/predictions/hooks/useFanPredictions.js', () => ({ default: vi.fn() }))

const demoMatch = {
  id: 'demo',
  matchName: 'MI vs CSK',
  team1: 'Mumbai Indians',
  team2: 'Chennai Super Kings',
  status: 'LIVE',
  currentInnings: 2,
  totalRuns: 80,
  wickets: 3,
  legalBalls: 60,
  overs: '10.0',
  runRate: 8,
  oversLimit: 20,
  targetRuns: 161,
  result: null,
  lastDeliverySeq: 60,
  innings: [],
}

afterEach(() => {
  vi.restoreAllMocks()
})

beforeEach(() => {
  useFanPredictions.mockReturnValue({
    completed: true,
    handleSubmit: vi.fn(),
    participantError: null,
    participantId: 'local-demo-player-01',
    predictionWindow: null,
    predictedRunBucket: '0',
    retry: vi.fn(),
    results: [],
    setPredictedRunBucket: vi.fn(),
    setWicketInOver: vi.fn(),
    state: {
      loading: false,
      error: null,
      submitError: null,
      submitting: false,
      leaderboard: [],
    },
    submittedPrediction: null,
    wicketInOver: false,
  })
})

describe('shared app experience', () => {
  it('renders guest header with sign in and sign up only', () => {
    render(<MemoryRouter><SiteHeader /></MemoryRouter>)

    expect(screen.getByRole('link', { name: 'Krikbuzz Live home' })).toHaveAttribute('href', '/')
    expect(screen.getByRole('link', { name: 'Sign in' })).toHaveAttribute('href', '/login')
    expect(screen.getByRole('link', { name: 'Sign up' })).toHaveAttribute('href', '/signup')
    expect(screen.queryByRole('link', { name: 'Matches' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Explore matches' })).not.toBeInTheDocument()
  })

  it('renders the not-found route and returns users to the dashboard', async () => {
    const router = createMemoryRouter(
      [{ path: '*', element: <NotFoundPage /> }],
      { initialEntries: ['/missing'] },
    )
    render(<RouterProvider router={router} />)

    expect(screen.getByRole('heading', { name: /can't find that part/i })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Return to the dashboard' })).toHaveAttribute('href', '/')
  })

  it('shows the route loading fallback until its lazy page resolves', async () => {
    let resolvePage
    const DeferredPage = lazy(() => new Promise((resolve) => {
      resolvePage = resolve
    }))
    render(
      <MemoryRouter>
        <LazyRoute Component={DeferredPage} />
      </MemoryRouter>,
    )

    expect(screen.getByRole('status', { name: 'Loading page' })).toBeInTheDocument()
    resolvePage({ default: () => <h1>Loaded match page</h1> })
    expect(await screen.findByRole('heading', { name: 'Loaded match page' })).toBeInTheDocument()
  })

  it('catches component errors without exposing raw error details', () => {
    vi.spyOn(console, 'error').mockImplementation(() => {})
    function BrokenPanel() {
      throw new Error('internal stack details')
    }

    render(<AppErrorBoundary><BrokenPanel /></AppErrorBoundary>)

    expect(screen.getByRole('alert')).toHaveTextContent('This part of the match centre is unavailable')
    expect(screen.queryByText('internal stack details')).not.toBeInTheDocument()
  })
})

describe('real match data views', () => {
  it('shows explicit empty and API-error states on the dashboard', () => {
    useBackendHealth.mockReturnValue({ status: 'online', error: null, retry: vi.fn() })
    useMatchData.mockReturnValue({
      status: 'empty',
      connectionStatus: 'connecting',
      matches: [],
      match: null,
      retry: vi.fn(),
      error: null,
    })
    const { rerender } = render(<MemoryRouter><HomePage /></MemoryRouter>)
    expect(screen.getByText('No matches in the feed')).toBeInTheDocument()
    expect(screen.getByText('No upcoming fixtures')).toBeInTheDocument()

    useMatchData.mockReturnValue({
      status: 'error',
      connectionStatus: 'reconnecting',
      matches: [],
      match: null,
      retry: vi.fn(),
      error: 'The match API returned HTTP 503.',
    })
    rerender(<MemoryRouter><HomePage /></MemoryRouter>)
    expect(screen.getByRole('heading', { name: 'Live scores are unavailable' })).toBeInTheDocument()
    expect(screen.getByText('The match API returned HTTP 503.')).toBeInTheDocument()
  })

  it('puts the live scoreboard before the introductory hero on the dashboard', () => {
    useBackendHealth.mockReturnValue({ status: 'online', error: null, retry: vi.fn() })
    useMatchData.mockReturnValue({
      status: 'ready',
      connectionStatus: 'connected',
      syncStatus: 'live',
      matches: [demoMatch],
      match: demoMatch,
      balls: [],
      retry: vi.fn(),
      error: null,
    })
    const { container } = render(<MemoryRouter><HomePage /></MemoryRouter>)

    const featuredMatch = container.querySelector('.home-featured')
    const hero = container.querySelector('.home-hero')
    expect(featuredMatch.compareDocumentPosition(hero) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(screen.getByText('80/3')).toBeInTheDocument()
    expect(screen.getByText('Live data')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /open match centre/i })).toHaveAttribute(
      'href',
      '/matches/demo',
    )
  })

  it('lets fans choose a run bucket and wicket outcome before submitting', () => {
    const handleSubmit = vi.fn((event) => event.preventDefault())
    const setPredictedRunBucket = vi.fn()
    const setWicketInOver = vi.fn()
    useFanPredictions.mockReturnValue({
      completed: false,
      handleSubmit,
      participantError: null,
      participantId: 'local-demo-player-01',
      predictionWindow: {
        open: true,
        innings: 1,
        overNumber: 2,
        legalBalls: 12,
        closeCondition: 'Locks when over 3 begins.',
      },
      predictedRunBucket: '0',
      retry: vi.fn(),
      results: [],
      setPredictedRunBucket,
      setWicketInOver,
      state: {
        loading: false,
        error: null,
        submitError: null,
        submitting: false,
        leaderboard: [],
      },
      submittedPrediction: null,
      wicketInOver: false,
    })

    render(
      <MemoryRouter>
        <FanPredictionsPanel
          match={demoMatch}
          connectionStatus="connected"
          predictionEvents={[]}
        />
      </MemoryRouter>,
    )
    fireEvent.change(screen.getByLabelText('Runs bucket'), { target: { value: '2' } })
    fireEvent.click(screen.getByLabelText('A wicket will fall'))
    fireEvent.submit(screen.getByRole('button', { name: 'Lock prediction' }).closest('form'))

    expect(setPredictedRunBucket).toHaveBeenCalledWith('2')
    expect(setWicketInOver).toHaveBeenCalledWith(true)
    expect(handleSubmit).toHaveBeenCalledOnce()
    expect(screen.getByText(/wicket picks are used as leaderboard tie-breakers/i)).toBeInTheDocument()
  })

  it('renders a match card with API score, status, and a detail link', () => {
    render(<MemoryRouter><MatchCard match={demoMatch} /></MemoryRouter>)

    expect(screen.getByText('80/3')).toBeInTheDocument()
    expect(screen.getByText('CRR 8.00')).toBeInTheDocument()
    expect(screen.getByRole('link', {
      name: 'Open MI vs CSK match centre',
    })).toHaveAttribute('href', '/matches/demo')
  })

  it('labels overs beyond the configured limit as preserved historical data', () => {
    render(
      <MemoryRouter>
        <MatchCard
          match={{
            ...demoMatch,
            status: 'ARCHIVED',
            legalBalls: 187,
            overs: '31.1',
          }}
        />
      </MemoryRouter>,
    )

    expect(screen.getByText('Historical record · 31.1 overs')).toBeInTheDocument()
    expect(screen.getByText('31.1 overs')).toBeInTheDocument()
  })

  it('shows chase metrics and renders subsequent live score updates', () => {
    const { rerender } = render(
      <Scoreboard match={demoMatch} connectionStatus="connected" />,
    )
    expect(screen.getByText('8.10')).toBeInTheDocument()
    expect(screen.getByText('Target')).toBeInTheDocument()

    rerender(
      <Scoreboard
        match={{ ...demoMatch, totalRuns: 86, legalBalls: 64, overs: '10.4' }}
        connectionStatus="connected"
      />,
    )
    expect(screen.getByText((_, element) => (
      element.tagName === 'STRONG' && element.textContent === '86/3'
    ))).toBeInTheDocument()
    expect(screen.getByText('Live updates connected')).toBeInTheDocument()
  })

  it('renders completed innings and the latest persisted delivery with cricket notation', () => {
    render(
      <>
        <InningsSummary
          innings={[{
            innings: 1,
            battingTeam: 'Mumbai Indians',
            runs: 156,
            wickets: 8,
            overs: '20.0',
            completed: true,
          }]}
        />
        <RecentDeliveries
          balls={[{
            seq: 4,
            overNumber: 0,
            ballNumber: 1,
            runs: 4,
            extras: 0,
            extraType: 'NONE',
            totalRuns: 4,
            wicket: false,
          }]}
        />
      </>,
    )

    expect(screen.getByText('Innings complete')).toBeInTheDocument()
    expect(screen.getByText('0.1')).toBeInTheDocument()
    expect(screen.getByTitle('4 runs')).toBeInTheDocument()
  })

  it('loads the requested match route and preserves the selected tab in the URL', async () => {
    useMatchData.mockReturnValue({
      status: 'ready',
      connectionStatus: 'connected',
      matches: [demoMatch],
      match: demoMatch,
      balls: [],
      commentary: [],
      commentaryStatus: 'ready',
      predictionEvents: [],
      discussionEvents: [],
      retry: vi.fn(),
      error: null,
    })
    const router = createMemoryRouter(
      [{ path: '/matches/:matchId', element: <MatchPage /> }],
      { initialEntries: ['/matches/demo?tab=predictions'] },
    )
    render(<RouterProvider router={router} />)

    expect(await screen.findByRole('heading', { name: demoMatch.matchName })).toBeInTheDocument()
    const predictionsTab = screen.getByRole('tab', { name: 'Predictions' })
    expect(predictionsTab).toHaveAttribute('aria-selected', 'true')

    fireEvent.click(screen.getByRole('tab', { name: 'Discussion' }))
    await waitFor(() => expect(router.state.location.search).toBe('?tab=discussion'))
    expect(screen.getByRole('tab', { name: 'Discussion' })).toHaveAttribute('aria-selected', 'true')
  })
})

describe('auth and role-aware UI', () => {
  it('shows user identity, role badge, and admin simulation controls only for admins', () => {
    const fanAuth = {
      user: { id: 1, name: 'Riya Fan', email: 'riya@example.com', role: 'fan', participantId: 'user-1' },
      token: 'fan-token',
      loading: false,
      isAuthenticated: true,
      isAdmin: false,
      login: vi.fn(),
      signup: vi.fn(),
      logout: vi.fn(),
    }
    const { rerender } = render(
      <AuthContext.Provider value={fanAuth}>
        <MemoryRouter>
          <SiteHeader />
          <AdminMatchControls match={demoMatch} />
        </MemoryRouter>
      </AuthContext.Provider>,
    )

    expect(screen.getByRole('link', { name: 'Explore matches' })).toHaveAttribute('href', '/matches')
    expect(screen.getByRole('link', { name: 'Fan zone' })).toHaveAttribute('href', '/#fan-zone')
    expect(screen.queryByRole('link', { name: 'Matches' })).not.toBeInTheDocument()
    expect(screen.queryByText('riya@example.com')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Simulate next delivery' })).not.toBeInTheDocument()

    // Open profile dropdown to reveal name, email, role, and Sign out
    fireEvent.click(screen.getByRole('button', { name: 'Account menu' }))
    expect(screen.getByText('Riya Fan')).toBeInTheDocument()
    expect(screen.getByText('riya@example.com')).toBeInTheDocument()
    expect(screen.getByText('fan')).toBeInTheDocument()
    expect(screen.getByRole('menuitem', { name: 'Sign out' })).toBeInTheDocument()

    // Close menu on Escape
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('menu', { name: 'User profile' })).not.toBeInTheDocument()

    const adminAuth = {
      ...fanAuth,
      user: { id: 2, name: 'Match Admin', email: 'admin@example.com', role: 'admin', participantId: 'user-2' },
      isAdmin: true,
    }
    rerender(
      <AuthContext.Provider value={adminAuth}>
        <MemoryRouter>
          <SiteHeader />
          <AdminMatchControls match={demoMatch} />
        </MemoryRouter>
      </AuthContext.Provider>,
    )

    fireEvent.click(screen.getByRole('button', { name: 'Account menu' }))
    expect(screen.getByText('Match Admin')).toBeInTheDocument()
    expect(screen.getByText('admin@example.com')).toBeInTheDocument()
    expect(screen.getAllByText('admin').length).toBeGreaterThanOrEqual(1)
    expect(screen.getByRole('button', { name: 'Simulate next delivery' })).toBeEnabled()
  })

  it('shows inline field validation errors before submitting invalid signup input', () => {
    const signup = vi.fn()
    const authValue = {
      user: null,
      token: null,
      loading: false,
      isAuthenticated: false,
      isAdmin: false,
      login: vi.fn(),
      signup,
      logout: vi.fn(),
    }
    render(
      <AuthContext.Provider value={authValue}>
        <MemoryRouter initialEntries={['/signup']}>
          <AuthPage mode="signup" />
        </MemoryRouter>
      </AuthContext.Provider>,
    )

    fireEvent.change(screen.getByLabelText('Display name'), { target: { value: 'A' } })
    fireEvent.change(screen.getByLabelText('Email address'), { target: { value: 'bad-email' } })
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: '123' } })
    fireEvent.click(screen.getByRole('button', { name: 'Create fan account' }))

    expect(screen.getByText('Display name must be at least 2 characters.')).toBeInTheDocument()
    expect(screen.getByText(/enter a valid email address/i)).toBeInTheDocument()
    expect(screen.getByText('Password must be at least 8 characters.')).toBeInTheDocument()
    expect(signup).not.toHaveBeenCalled()
  })

  it('submits signup credentials through the auth context', async () => {
    const signup = vi.fn().mockResolvedValue({
      id: 3, name: 'Aarav Sharma', email: 'aarav@example.com', role: 'fan',
    })
    const authValue = {
      user: null,
      token: null,
      loading: false,
      isAuthenticated: false,
      isAdmin: false,
      login: vi.fn(),
      signup,
      logout: vi.fn(),
    }
    render(
      <AuthContext.Provider value={authValue}>
        <MemoryRouter initialEntries={['/signup']}>
          <AuthPage mode="signup" />
        </MemoryRouter>
      </AuthContext.Provider>,
    )

    fireEvent.change(screen.getByLabelText('Display name'), { target: { value: 'Aarav Sharma' } })
    fireEvent.change(screen.getByLabelText('Email address'), { target: { value: 'aarav@example.com' } })
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'StrongPass123!' } })
    fireEvent.click(screen.getByRole('button', { name: 'Create fan account' }))

    await waitFor(() => expect(signup).toHaveBeenCalledWith({
      name: 'Aarav Sharma',
      email: 'aarav@example.com',
      password: 'StrongPass123!',
    }))
  })

  it('shows landing page when signed out and redirects protected routes to login', async () => {
    const guestRouter = createMemoryRouter(
      [
        { path: '/', element: <HomeEntry /> },
        { path: '/matches', element: <RequireAuth><div>Protected matches</div></RequireAuth> },
        { path: '/login', element: <div>Login destination</div> },
      ],
      { initialEntries: ['/'] },
    )
    const { unmount } = render(<RouterProvider router={guestRouter} />)

    expect(screen.getByRole('link', { name: /get started/i })).toHaveAttribute('href', '/login')
    expect(screen.queryByRole('link', { name: /create fan account/i })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Sign in' })).not.toBeInTheDocument()
    expect(screen.queryByText('System status')).not.toBeInTheDocument()
    unmount()

    const protectedRouter = createMemoryRouter(
      [
        { path: '/matches', element: <RequireAuth><div>Protected matches</div></RequireAuth> },
        { path: '/login', element: <div>Login destination</div> },
      ],
      { initialEntries: ['/matches'] },
    )
    render(<RouterProvider router={protectedRouter} />)
    expect(await screen.findByText('Login destination')).toBeInTheDocument()
    expect(screen.queryByText('Protected matches')).not.toBeInTheDocument()
  })
})
