import {createElement} from 'react';
import {act, renderHook} from '@testing-library/react';
import {subscribeToAuth, type AuthState} from '../utils/auth';
import useAuth, {AuthContext, useAuthState, type AuthStatus} from './useAuth';

jest.mock('../utils/auth', () => ({subscribeToAuth: jest.fn()}));

const signedIn: AuthState = {
  status: 'signedIn',
  uid: 'user1',
  providers: ['google'],
  email: 'rowan@example.com',
};

// Captures the callback useAuthState gives subscribeToAuth, so a test can
// report auth changes through it.
function mockSubscription() {
  const unsubscribe = jest.fn();
  let report: (state: AuthState) => void = () => {};
  jest.mocked(subscribeToAuth).mockImplementation((onChange) => {
    report = onChange;
    return unsubscribe;
  });
  return {report: (state: AuthState) => act(() => report(state)), unsubscribe};
}

describe('useAuthState', () => {
  it('starts unknown, before Firebase reports', () => {
    mockSubscription();
    const {result} = renderHook(() => useAuthState());

    expect(result.current).toEqual({status: 'unknown'});
  });

  it('follows each state Firebase reports', () => {
    const {report} = mockSubscription();
    const {result} = renderHook(() => useAuthState());

    report({status: 'signedOut'});
    expect(result.current).toEqual({status: 'signedOut'});

    report(signedIn);
    expect(result.current).toEqual(signedIn);

    // signing out in another tab reaches this one the same way
    report({status: 'signedOut'});
    expect(result.current).toEqual({status: 'signedOut'});
  });

  it('subscribes once, and stops on unmount', () => {
    const {unsubscribe} = mockSubscription();
    const {rerender, unmount} = renderHook(() => useAuthState());

    rerender();
    expect(subscribeToAuth).toHaveBeenCalledTimes(1);

    unmount();
    expect(unsubscribe).toHaveBeenCalled();
  });
});

describe('useAuth', () => {
  it('is unknown without a provider', () => {
    const {result} = renderHook(() => useAuth());

    expect(result.current).toEqual({status: 'unknown'});
  });

  it('reads the nearest AuthContext', () => {
    const value: AuthStatus = signedIn;
    const {result} = renderHook(() => useAuth(), {
      wrapper: ({children}) =>
        createElement(AuthContext.Provider, {value}, children),
    });

    expect(result.current).toBe(value);
  });
});
