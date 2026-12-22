import { Component } from 'react'
import ErrorState from '../../components/ui/ErrorState.jsx'

export default class AppErrorBoundary extends Component {
  state = { hasError: false }

  static getDerivedStateFromError() {
    return { hasError: true }
  }

  componentDidCatch(error, info) {
    console.error('Krikbuzz Live UI boundary caught an error.', error, info)
  }

  render() {
    if (this.state.hasError) {
      return (
        <ErrorState
          title="This part of the match centre is unavailable"
          description="An unexpected display error occurred. You can retry or return to the home page."
          onRetry={() => this.setState({ hasError: false })}
        />
      )
    }

    return this.props.children
  }
}
