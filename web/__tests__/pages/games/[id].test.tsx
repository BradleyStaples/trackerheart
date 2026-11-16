import {render, screen} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import {useState} from 'react';
import useAuth from '../../../src/hooks/useAuth';
import useGame from '../../../src/hooks/useGame';
import GamePage from '../../../src/pages/games/[id]';
import type {Game} from '../../../src/utils/types';

// renders the title in place, and React moves it into document.head
jest.mock('next/head', () => ({
  __esModule: true,
  default: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

jest.mock('next/router', () => ({useRouter: jest.fn()}));
jest.mock('../../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../../../src/components/SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));
jest.mock('../../../src/hooks/useGame', () => ({
  __esModule: true,
  default: jest.fn(),
}));
// Stands in for the form, which has its own tests. It keeps the name it was
// first given, like the form's draft, so a remount shows up as a new name.
jest.mock('../../../src/components/Game', () => ({
  __esModule: true,
  default: function GameForm({game}: {game: Game | undefined}) {
    const [name] = useState(game?.name);
    return <p>Form for {name}</p>;
  },
}));

const game: Game = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

function mockQuery(query: NextRouter['query']) {
  jest.mocked(useRouter).mockReturnValue({query} as NextRouter);
}

describe('Game page', () => {
  beforeEach(() => {
    mockQuery({id: 'game1'});
    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'gm',
        providers: ['google'],
        email: null,
      });
  });

  it.each([
    ['signed out', 'signedOut'],
    ['the sign-in state is unknown', 'unknown'],
  ] as const)("doesn't follow the Game while %s", (_, status) => {
    jest.mocked(useAuth).mockReturnValue({status});
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(useGame).toHaveBeenCalledWith(undefined);
    expect(screen.queryByText('Loading...')).not.toBeInTheDocument();
  });

  it('shows the sign-in panel in place of the Game while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(document.title).toBe('Game | Trackerheart');
  });

  it('shows nothing in place of the Game while the state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('follows the Game once the user signs in, staying on the page', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    jest.mocked(useGame).mockReturnValue(undefined);
    const {rerender} = render(<GamePage />);

    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'gm',
        providers: ['apple'],
        email: null,
      });
    jest.mocked(useGame).mockReturnValue(game);
    rerender(<GamePage />);

    expect(useGame).toHaveBeenLastCalledWith('game1');
    expect(screen.getByText('Form for The Sunken Keep')).toBeInTheDocument();
    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('follows the Game in the URL', () => {
    jest.mocked(useGame).mockReturnValue(game);
    render(<GamePage />);

    expect(useGame).toHaveBeenCalledWith('game1');
    expect(screen.getByText('Form for The Sunken Keep')).toBeInTheDocument();
  });

  it('waits for the id while the router is still reading the URL', () => {
    mockQuery({});
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(useGame).toHaveBeenCalledWith(undefined);
    expect(screen.getByText('Loading...')).toBeInTheDocument();
  });

  it('ignores a repeated id', () => {
    mockQuery({id: ['game1', 'game2']});
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(useGame).toHaveBeenCalledWith(undefined);
  });

  it('shows Loading... until the Game arrives', () => {
    jest.mocked(useGame).mockReturnValue(undefined);
    render(<GamePage />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading...');
    expect(screen.queryByText(/Form for/)).not.toBeInTheDocument();
  });

  it("says so, with a way Home, when the Game doesn't exist or isn't the user's", () => {
    jest.mocked(useGame).mockReturnValue(null);
    render(<GamePage />);

    expect(screen.getByText('Game not found.')).toBeInTheDocument();
    expect(screen.getByRole('link', {name: 'Home'})).toHaveAttribute(
      'href',
      '/',
    );
    expect(screen.queryByText('Loading...')).not.toBeInTheDocument();
  });

  it('starts a fresh form for a different Game', () => {
    jest.mocked(useGame).mockReturnValue(game);
    const {rerender} = render(<GamePage />);

    jest
      .mocked(useGame)
      .mockReturnValue({...game, id: 'game2', name: 'Ashfall'});
    rerender(<GamePage />);
    expect(screen.getByText('Form for Ashfall')).toBeInTheDocument();
  });

  it('keeps the form when the same Game changes', () => {
    jest.mocked(useGame).mockReturnValue(game);
    const {rerender} = render(<GamePage />);

    jest.mocked(useGame).mockReturnValue({...game, name: 'Renamed'});
    rerender(<GamePage />);
    expect(screen.getByText('Form for The Sunken Keep')).toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    jest.mocked(useGame).mockReturnValue(game);
    render(<GamePage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it.each([
    ['its name', game, 'The Sunken Keep | Trackerheart'],
    ['loading', undefined, 'Game | Trackerheart'],
    ['not found', null, 'Game not found | Trackerheart'],
  ])('titles the page when %s', (_, value, title) => {
    jest.mocked(useGame).mockReturnValue(value);
    render(<GamePage />);

    expect(document.title).toBe(title);
  });

  it.each([
    ['its name', game, 'The Sunken Keep'],
    ['loading', undefined, 'Game'],
    ['not found', null, 'Game'],
  ])('names the screen in a heading when %s', (_, value, heading) => {
    jest.mocked(useGame).mockReturnValue(value);
    render(<GamePage />);

    expect(
      screen.getByRole('heading', {level: 2, name: heading}),
    ).toBeInTheDocument();
  });
});
