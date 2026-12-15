import {render, screen} from '@testing-library/react';
import useDataStore from '../hooks/useDataStore';
import type {Game} from '../utils/types';
import GameMaster from './GameMaster';

jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));

const games: Game[] = [
  {
    id: 'game1',
    name: 'The Sunken Keep',
    gameMasterName: 'Robin',
    fear: 3,
    shareCode: 'ABC123',
    ownerUid: 'gm',
  },
  {
    id: 'game2',
    name: 'Ashfall',
    gameMasterName: 'Robin',
    fear: 0,
    shareCode: 'XYZ789',
    ownerUid: 'gm',
  },
];

function mockGames(result: Game[]) {
  const getGames = jest.fn().mockResolvedValue(result);
  jest
    .mocked(useDataStore)
    .mockReturnValue({getGames} as unknown as ReturnType<typeof useDataStore>);
  return getGames;
}

describe('GameMaster', () => {
  it('shows no Games and no empty message until the fetch finishes', async () => {
    let resolve: (result: Game[]) => void = () => {};
    const getGames = jest.fn(
      () => new Promise<Game[]>((done) => (resolve = done)),
    );
    jest
      .mocked(useDataStore)
      .mockReturnValue({getGames} as unknown as ReturnType<
        typeof useDataStore
      >);
    render(<GameMaster />);

    expect(
      screen.queryByText('You do not have any Games.'),
    ).not.toBeInTheDocument();
    // the heading and Add button show throughout
    expect(
      screen.getByRole('heading', {name: 'As GM, Your Games:'}),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'Add New Game'}),
    ).toBeInTheDocument();

    resolve(games);
    expect(
      await screen.findByRole('link', {name: 'The Sunken Keep'}),
    ).toBeInTheDocument();
    expect(
      screen.queryByText('You do not have any Games.'),
    ).not.toBeInTheDocument();
  });

  it("links to each of the user's Games", async () => {
    mockGames(games);
    render(<GameMaster />);

    expect(
      await screen.findByRole('link', {name: 'The Sunken Keep'}),
    ).toHaveAttribute('href', '/games/game1');
    expect(screen.getByRole('link', {name: 'Ashfall'})).toHaveAttribute(
      'href',
      '/games/game2',
    );
    expect(
      screen.queryByText('You do not have any Games.'),
    ).not.toBeInTheDocument();
  });

  it('says so when the user has no Games', async () => {
    mockGames([]);
    render(<GameMaster />);

    expect(
      await screen.findByText('You do not have any Games.'),
    ).toBeInTheDocument();
  });

  it('links to a new Game', async () => {
    mockGames([]);
    render(<GameMaster />);

    expect(
      await screen.findByRole('link', {name: 'Add New Game'}),
    ).toHaveAttribute('href', '/games/new');
  });

  it('fetches the Games once', async () => {
    const getGames = mockGames(games);
    const {rerender} = render(<GameMaster />);
    await screen.findByRole('link', {name: 'Ashfall'});

    rerender(<GameMaster />);
    expect(getGames).toHaveBeenCalledTimes(1);
  });
});
