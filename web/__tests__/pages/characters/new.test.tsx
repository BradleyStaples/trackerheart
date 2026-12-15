import {render, screen} from '@testing-library/react';
import useAuth from '../../../src/hooks/useAuth';
import NewCharacterPage from '../../../src/pages/characters/new';
import type {Character} from '../../../src/utils/types';

jest.mock('../../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
// Stand in for the form and the sign-in panel, which have their own tests.
jest.mock('../../../src/components/Character', () => ({
  __esModule: true,
  default: ({character}: {character: Character | undefined}) => (
    <p>{character ? 'Existing Character form' : 'New Character form'}</p>
  ),
}));
jest.mock('../../../src/components/SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));

describe('New Character page', () => {
  beforeEach(() => {
    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'player',
        providers: ['apple'],
        email: null,
      });
  });

  it('shows an empty Character form', () => {
    render(<NewCharacterPage />);

    expect(screen.getByText('New Character form')).toBeInTheDocument();
  });

  it('shows the sign-in panel in place of the form while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    render(<NewCharacterPage />);

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(screen.queryByText('New Character form')).not.toBeInTheDocument();
    expect(
      screen.getByRole('heading', {level: 2, name: 'New Character'}),
    ).toBeInTheDocument();
  });

  it('shows neither while the sign-in state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    render(<NewCharacterPage />);

    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
    expect(screen.queryByText('New Character form')).not.toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    render(<NewCharacterPage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it('names the screen in a heading', () => {
    render(<NewCharacterPage />);

    expect(
      screen.getByRole('heading', {level: 2, name: 'New Character'}),
    ).toBeInTheDocument();
  });
});
