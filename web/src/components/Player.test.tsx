import {render, screen} from '@testing-library/react';
import useDataStore from '../hooks/useDataStore';
import type {Character} from '../utils/types';
import Player from './Player';

jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));

const baseCharacter: Omit<Character, 'id' | 'name'> = {
  playerName: 'Sam',
  hope: 2,
  stress: 0,
  maxStress: 6,
  hitPoints: 0,
  maxHitPoints: 6,
  armorSlots: 0,
  maxArmorSlots: 3,
  ownerUid: 'player',
};

const characters: Character[] = [
  {...baseCharacter, id: 'char1', name: 'Ember'},
  {...baseCharacter, id: 'char2', name: 'Ash'},
];

function mockCharacters(result: Character[]) {
  const getCharacters = jest.fn().mockResolvedValue(result);
  jest
    .mocked(useDataStore)
    .mockReturnValue({getCharacters} as unknown as ReturnType<
      typeof useDataStore
    >);
  return getCharacters;
}

describe('Player', () => {
  it('shows no Characters and no empty message until the fetch finishes', async () => {
    let resolve: (result: Character[]) => void = () => {};
    const getCharacters = jest.fn(
      () => new Promise<Character[]>((done) => (resolve = done)),
    );
    jest
      .mocked(useDataStore)
      .mockReturnValue({getCharacters} as unknown as ReturnType<
        typeof useDataStore
      >);
    render(<Player />);

    expect(
      screen.queryByText('You do not have any Characters.'),
    ).not.toBeInTheDocument();
    // the heading and Add button show throughout
    expect(
      screen.getByRole('heading', {name: 'As a Player, Your Characters:'}),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'Add New Character'}),
    ).toBeInTheDocument();

    resolve([]);
    expect(
      await screen.findByText('You do not have any Characters.'),
    ).toBeInTheDocument();
  });

  it('has its heading', async () => {
    mockCharacters([]);
    render(<Player />);

    expect(
      await screen.findByRole('heading', {
        name: 'As a Player, Your Characters:',
      }),
    ).toBeInTheDocument();
  });

  it("links to each of the user's Characters", async () => {
    mockCharacters(characters);
    render(<Player />);

    expect(await screen.findByRole('link', {name: 'Ember'})).toHaveAttribute(
      'href',
      '/characters/char1',
    );
    expect(screen.getByRole('link', {name: 'Ash'})).toHaveAttribute(
      'href',
      '/characters/char2',
    );
    expect(
      screen.queryByText('You do not have any Characters.'),
    ).not.toBeInTheDocument();
  });

  it('says so when the user has no Characters', async () => {
    mockCharacters([]);
    render(<Player />);

    expect(
      await screen.findByText('You do not have any Characters.'),
    ).toBeInTheDocument();
  });

  it('links to a new Character', async () => {
    mockCharacters([]);
    render(<Player />);

    expect(
      await screen.findByRole('link', {name: 'Add New Character'}),
    ).toHaveAttribute('href', '/characters/new');
  });

  it('fetches the Characters once', async () => {
    const getCharacters = mockCharacters(characters);
    const {rerender} = render(<Player />);
    await screen.findByRole('link', {name: 'Ash'});

    rerender(<Player />);
    expect(getCharacters).toHaveBeenCalledTimes(1);
  });

  it("ignores Characters that arrive after it's gone", async () => {
    let resolve!: (value: Character[]) => void;
    jest
      .mocked(useDataStore)
      .mockReturnValue({
        getCharacters: () => new Promise((r) => (resolve = r)),
      } as unknown as ReturnType<typeof useDataStore>);
    const consoleError = jest.spyOn(console, 'error');
    const {unmount} = render(<Player />);

    unmount();
    resolve(characters);
    await Promise.resolve();
    expect(consoleError).not.toHaveBeenCalled();
    consoleError.mockRestore();
  });
});
