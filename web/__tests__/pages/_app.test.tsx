import {act, render, screen} from '@testing-library/react';
import type {AppProps} from 'next/app';
import useAuth from '../../src/hooks/useAuth';
import App from '../../src/pages/_app';
import {subscribeToAuth, type AuthState} from '../../src/utils/auth';

// _document.tsx isn't tested: its Html, Main and NextScript only render inside
// Next.js's own document rendering.

jest.mock('../../src/utils/auth', () => ({
  subscribeToAuth: jest.fn(() => () => {}),
}));

function Page({greeting}: {greeting: string}) {
  return <p>{greeting}</p>;
}

// shows the sign-in state the page sees through useAuth
function AuthPage() {
  return <p>{useAuth().status}</p>;
}

function renderApp(Component: React.ComponentType<never>, pageProps = {}) {
  return render(<App {...({Component, pageProps} as unknown as AppProps)} />);
}

describe('App', () => {
  it('renders the page with its props, inside the Layout', () => {
    renderApp(Page, {greeting: 'Hello'});

    const page = screen.getByText('Hello');
    // Layout's wrapper, which carries the font variables
    expect(page.parentElement).toHaveClass('variable');
  });

  it('gives pages the sign-in state, unknown until Firebase reports', () => {
    let report: (state: AuthState) => void = () => {};
    jest.mocked(subscribeToAuth).mockImplementation((onChange) => {
      report = onChange;
      return () => {};
    });
    renderApp(AuthPage);
    expect(screen.getByText('unknown')).toBeInTheDocument();

    act(() => report({status: 'signedOut'}));
    expect(screen.getByText('signedOut')).toBeInTheDocument();

    act(() =>
      report({status: 'signedIn', uid: 'u', providers: ['apple'], email: null}),
    );
    expect(screen.getByText('signedIn')).toBeInTheDocument();
  });
});
