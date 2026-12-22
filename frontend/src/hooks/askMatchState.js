export const initialAskMatchState = {
  messages: [],
  pendingId: null,
}

export function askMatchReducer(state, action) {
  switch (action.type) {
    case 'start':
      if (state.pendingId !== null) return state
      return {
        messages: [...state.messages, {
          id: action.id,
          question: action.question,
          status: 'loading',
        }],
        pendingId: action.id,
      }
    case 'success':
      return {
        messages: state.messages.map((message) =>
          message.id === action.id
            ? {
                ...message,
                answer: action.answer,
                source: action.source,
                status: 'success',
              }
            : message,
        ),
        pendingId: state.pendingId === action.id ? null : state.pendingId,
      }
    case 'failure':
      return {
        messages: state.messages.map((message) =>
          message.id === action.id
            ? { ...message, error: action.error, status: 'error' }
            : message,
        ),
        pendingId: state.pendingId === action.id ? null : state.pendingId,
      }
    case 'reset':
      return initialAskMatchState
    default:
      return state
  }
}
