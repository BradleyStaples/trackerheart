import {render, screen} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import {useState} from 'react';
import useGame from '../../../src/hooks/useGame';
import GamePage from '../../../src/pages/games/[id]';
import type {Game} from '../../../src/utils/types';

// renders the title in place, and React moves it into document.head
jest.mock('next/head', () => ({
  __esModule: true,
  default: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

jest.mock('next/router', () => ({useRouter: jest.fn()}));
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
