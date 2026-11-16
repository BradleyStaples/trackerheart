import {render, screen} from '@testing-library/react';
import {useEffect} from 'react';
import useAuth, {type AuthStatus} from '../../src/hooks/useAuth';
import HomePage from '../../src/pages/index';

jest.mock('../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
// Stand in for the lists and the sign-in panel, which have their own tests.
// The lists count their mounts, since each mount fetches.
const mountLists = jest.fn();
jest.mock('../../src/components/Tracker', () => ({
  __esModule: true,
  default: function Lists() {
    useEffect(() => mountLists(), []);
    return <p>Games and Characters</p>;
  },
}));
jest.mock('../../src/components/SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));

function signedInAs(uid: string): AuthStatus {
  return {status: 'signedIn', uid, providers: ['google'], email: null};
}

describe('Home page', () => {
  beforeEach(() => {
    jest.mocked(useAuth).mockReturnValue(signedInAs('user1'));
  });

  it('shows the app title and subtitle', () => {
    render(<HomePage />);

    expect(screen.getByRole('heading', {level: 1})).toHaveTextContent(
      'Trackerheart',
    );
    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'An app to track GM & Player resources in Daggerheart',
    );
  });

  it("shows the user's Games and Characters once signed in", () => {
    render(<HomePage />);

    expect(screen.getByText('Games and Characters')).toBeInTheDocument();
    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('shows the sign-in panel in place of the lists while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    render(<HomePage />);

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(screen.queryByText('Games and Characters')).not.toBeInTheDocument();
    expect(
      screen.queryByRole('link', {name: 'Account'}),
    ).not.toBeInTheDocument();
  });

  it('shows neither while the sign-in state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    render(<HomePage />);

    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
    expect(screen.queryByText('Games and Characters')).not.toBeInTheDocument();
    // the title and footer still show
    expect(screen.getByRole('heading', {level: 1})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it('shows the lists in place of the panel after signing in', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    const {rerender} = render(<HomePage />);

    jest.mocked(useAuth).mockReturnValue(signedInAs('user1'));
    rerender(<HomePage />);

    expect(screen.getByText('Games and Characters')).toBeInTheDocument();
    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('refetches the lists when a different user signs in', () => {
    const {rerender} = render(<HomePage />);
    expect(mountLists).toHaveBeenCalledTimes(1);

    rerender(<HomePage />);
    expect(mountLists).toHaveBeenCalledTimes(1);

    jest.mocked(useAuth).mockReturnValue(signedInAs('user2'));
    rerender(<HomePage />);
    expect(mountLists).toHaveBeenCalledTimes(2);
  });

  it('has no Back button', () => {
    render(<HomePage />);

    expect(screen.queryByRole('link', {name: 'Back'})).not.toBeInTheDocument();
  });

  it('ends with License & Credits, How To Play and Account once signed in', () => {
    render(<HomePage />);

    const links = screen.getAllByRole('link');
    expect(links.at(-3)).toHaveTextContent('Account');
    expect(links.at(-3)).toHaveAttribute('href', '/account');
    expect(links.at(-2)).toHaveTextContent('License & Credits');
    expect(links.at(-1)).toHaveTextContent('How To Play');
  });

  it.each([
    ['signed out', {status: 'signedOut'}],
    ['the sign-in state is unknown', {status: 'unknown'}],
  ] as [string, AuthStatus][])(
    'ends with License & Credits and How To Play while %s',
    (_, status) => {
      jest.mocked(useAuth).mockReturnValue(status);
      render(<HomePage />);

      const links = screen.getAllByRole('link');
      expect(links.at(-2)).toHaveTextContent('License & Credits');
      expect(links.at(-1)).toHaveTextContent('How To Play');
      expect(
        screen.queryByRole('link', {name: 'Account'}),
      ).not.toBeInTheDocument();
    },
  );
});
