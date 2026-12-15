import {createContext, useContext, useEffect, useState} from 'react';
import {subscribeToAuth, type AuthState} from '../utils/auth';

// The sign-in state, with a third value, unknown, for before Firebase has
// restored any saved session (see "Before the sign-in state is known" in
// docs/requirements.md). Pages are prerendered without a session, so every
// page starts unknown, and nothing treats unknown as signed out.
export type AuthStatus = {status: 'unknown'} | AuthState;

const UNKNOWN: AuthStatus = {status: 'unknown'};

// Provided once, in _app.tsx, so every page shares one subscription.
export const AuthContext = createContext<AuthStatus>(UNKNOWN);

// Follows Firebase Auth for the AuthContext provider. Firebase shares the
// session between tabs of the same browser, so signing in or out in one tab
// updates every tab.
export function useAuthState(): AuthStatus {
  const [state, setState] = useState<AuthStatus>(UNKNOWN);

  useEffect(() => subscribeToAuth(setState), []);

  return state;
}

// The current sign-in state, from the nearest AuthContext.
export default function useAuth(): AuthStatus {
  return useContext(AuthContext);
}
