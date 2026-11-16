import {render, screen} from '@testing-library/react';
import useAuth from '../../../src/hooks/useAuth';
import NewGamePage from '../../../src/pages/games/new';
import type {Game} from '../../../src/utils/types';

jest.mock('../../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
// Stand in for the form and the sign-in panel, which have their own tests.
jest.mock('../../../src/components/Game', () => ({
  __esModule: true,
  default: ({game}: {game: Game | undefined}) => (
    <p>{game ? 'Existing Game form' : 'New Game form'}</p>
  ),
}));
jest.mock('../../../src/components/SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));

describe('New Game page', () => {
  beforeEach(() => {
    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'gm',
        providers: ['google'],
        email: null,
      });
  });

  it('shows an empty Game form', () => {
    render(<NewGamePage />);

    expect(screen.getByText('New Game form')).toBeInTheDocument();
  });

  it('shows the sign-in panel in place of the form while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    render(<NewGamePage />);

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(screen.queryByText('New Game form')).not.toBeInTheDocument();
    expect(
      screen.getByRole('heading', {level: 2, name: 'New Game'}),
    ).toBeInTheDocument();
  });

  it('shows neither while the sign-in state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    render(<NewGamePage />);

    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
    expect(screen.queryByText('New Game form')).not.toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    render(<NewGamePage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it('names the screen in a heading', () => {
    render(<NewGamePage />);

    expect(
      screen.getByRole('heading', {level: 2, name: 'New Game'}),
    ).toBeInTheDocument();
  });
});
