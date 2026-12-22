import { mergePredictionResults } from '../../live-score/hooks/matchUpdates.js'

export const initialFanPredictionState = {
  openPrediction: null,
  results: [],
  leaderboard: [],
  loading: true,
  error: null,
  submitting: false,
  submitError: null,
}

export function fanPredictionReducer(state, action) {
  switch (action.type) {
    case 'load-start':
      return { ...state, loading: state.openPrediction === null, error: null }
    case 'load-success':
      return {
        ...state,
        openPrediction: action.openPrediction,
        results: mergePredictionResults(action.results ?? [], state.results),
        leaderboard: action.leaderboard ?? [],
        loading: false,
        error: null,
      }
    case 'load-failure':
      return { ...state, loading: false, error: action.error }
    case 'submit-start':
      return { ...state, submitting: true, submitError: null }
    case 'submit-success':
      return {
        ...state,
        submitting: false,
        results: mergePredictionResults(state.results, [action.prediction]),
      }
    case 'submit-failure':
      return { ...state, submitting: false, submitError: action.error }
    case 'live-result':
      return {
        ...state,
        results: mergePredictionResults(state.results, [action.prediction]),
      }
    default:
      return state
  }
}
