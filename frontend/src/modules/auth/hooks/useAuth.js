import { useContext } from 'react'
import { AuthContext } from '../context/authContextValue.js'

const signedOutFallback = {
  user: null,
  token: null,
  loading: false,
  isAuthenticated: false,
  isAdmin: false,
  login: async () => {
    throw new Error('Authentication provider is not mounted.')
  },
  signup: async () => {
    throw new Error('Authentication provider is not mounted.')
  },
  logout: () => {},
}

export default function useAuth() {
  return useContext(AuthContext) ?? signedOutFallback
}
