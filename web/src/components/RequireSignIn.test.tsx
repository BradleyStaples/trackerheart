import {render, screen} from '@testing-library/react';
import useAuth from '../hooks/useAuth';
import RequireSignIn from './RequireSignIn';

jest.mock('../hooks/useAuth', () => ({__esModule: true, default: jest.fn()}));
// Stands in for the panel, which has its own tests.
jest.mock('./SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));

function renderGate() {
  return render(
    <RequireSignIn>
      <p>Page content</p>
    </RequireSignIn>,
  );
}

describe('RequireSignIn', () => {
  it('shows nothing while the sign-in state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    const {container} = renderGate();

    expect(container).toBeEmptyDOMElement();
  });

  it('shows the sign-in panel in place of the content while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    renderGate();

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(screen.queryByText('Page content')).not.toBeInTheDocument();
  });

  it('shows the content once signed in, without leaving the page', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    const {rerender} = renderGate();

    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'user1',
        providers: ['apple'],
        email: null,
      });
    rerender(
      <RequireSignIn>
        <p>Page content</p>
      </RequireSignIn>,
    );

    expect(screen.getByText('Page content')).toBeInTheDocument();
    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });
});
