import { RouterProvider } from 'react-router-dom'
import AppErrorBoundary from './boundaries/AppErrorBoundary.jsx'
import { router } from './router.jsx'
import '../styles/tokens.css'
import '../styles/typography.css'
import '../styles/global.css'
import '../styles/components.css'
import '../modules/home/styles/home.css'
import '../modules/matches/styles/match.css'
import '../modules/live-score/styles/live-score.css'
import '../modules/commentary/styles/commentary.css'
import '../modules/ask-match/styles/ask-match.css'
import '../modules/predictions/styles/predictions.css'
import '../modules/discussions/styles/discussions.css'

function App() {
  return (
    <AppErrorBoundary>
      <RouterProvider router={router} />
    </AppErrorBoundary>
  )
}

export default App
