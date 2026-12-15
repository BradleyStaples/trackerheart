import {renderHook} from '@testing-library/react';
import {
  createCharacter,
  createGame,
  deleteAccountData,
  deleteCharacter,
  deleteGame,
  getCharactersForCurrentUser,
  getGamesForCurrentUser,
  joinGame,
  removeCharacterFromGame,
  updateCharacter,
  updateGame,
} from '../utils/firestore';
import type {CharacterInput, Game, GameInput} from '../utils/types';
import useDataStore from './useDataStore';

jest.mock('../utils/firestore', () => ({
  getGamesForCurrentUser: jest.fn(),
  getCharactersForCurrentUser: jest.fn(),
  createGame: jest.fn(),
  updateGame: jest.fn(),
  deleteGame: jest.fn(),
  createCharacter: jest.fn(),
  updateCharacter: jest.fn(),
  deleteCharacter: jest.fn(),
  joinGame: jest.fn(),
  removeCharacterFromGame: jest.fn(),
  deleteAccountData: jest.fn(),
}));

const gameInput: GameInput = {
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 0,
};

const game: Game = {
  ...gameInput,
  id: 'game1',
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

const characterInput: CharacterInput = {
  name: 'Ember',
  playerName: 'Sam',
  hope: 2,
  stress: 0,
  maxStress: 6,
  hitPoints: 0,
  maxHitPoints: 6,
  armorSlots: 0,
  maxArmorSlots: 3,
};

describe('useDataStore', () => {
  let store: ReturnType<typeof useDataStore>;
  beforeEach(() => {
    store = renderHook(useDataStore).result.current;
  });

  describe('getGames and getCharacters', () => {
    it("resolve to the user's documents", async () => {
      jest.mocked(getGamesForCurrentUser).mockResolvedValue([game]);
      jest.mocked(getCharactersForCurrentUser).mockResolvedValue([]);

      await expect(store.getGames()).resolves.toEqual([game]);
      await expect(store.getCharacters()).resolves.toEqual([]);
    });

    it('log errors and resolve to an empty list', async () => {
      const consoleError = jest
        .spyOn(console, 'error')
        .mockImplementation(() => {});
      const error = new Error('offline');
      jest.mocked(getGamesForCurrentUser).mockRejectedValue(error);
      jest.mocked(getCharactersForCurrentUser).mockRejectedValue(error);

      await expect(store.getGames()).resolves.toEqual([]);
      await expect(store.getCharacters()).resolves.toEqual([]);
      expect(consoleError).toHaveBeenCalledTimes(2);
      expect(consoleError).toHaveBeenCalledWith(error);
      consoleError.mockRestore();
    });
  });

  describe('saveGame', () => {
    it('creates a Game when no id is given', async () => {
      jest.mocked(createGame).mockResolvedValue('newGame');

      await expect(store.saveGame(gameInput)).resolves.toBe('newGame');
      expect(createGame).toHaveBeenCalledWith(gameInput);
      expect(updateGame).not.toHaveBeenCalled();
    });

    it('updates the Game, without its id in the fields, when an id is given', async () => {
      jest.mocked(updateGame).mockResolvedValue();

      await expect(store.saveGame({...gameInput, id: 'game1'})).resolves.toBe(
        'game1',
      );
      expect(updateGame).toHaveBeenCalledWith('game1', gameInput);
      expect(createGame).not.toHaveBeenCalled();
    });

    it('leaves errors to the caller', async () => {
      const error = new Error('denied');
      jest.mocked(updateGame).mockRejectedValue(error);

      await expect(store.saveGame({...gameInput, id: 'game1'})).rejects.toBe(
        error,
      );
    });
  });

  describe('saveCharacter', () => {
    it('creates a Character when no id is given', async () => {
      jest.mocked(createCharacter).mockResolvedValue('newCharacter');

      await expect(store.saveCharacter(characterInput)).resolves.toBe(
        'newCharacter',
      );
      expect(createCharacter).toHaveBeenCalledWith(characterInput);
      expect(updateCharacter).not.toHaveBeenCalled();
    });

    it('updates the Character, without its id in the fields, when an id is given', async () => {
      jest.mocked(updateCharacter).mockResolvedValue();

      await expect(
        store.saveCharacter({...characterInput, id: 'char1'}),
      ).resolves.toBe('char1');
      expect(updateCharacter).toHaveBeenCalledWith('char1', characterInput);
      expect(createCharacter).not.toHaveBeenCalled();
    });

    it('leaves errors to the caller', async () => {
      const error = new Error('denied');
      jest.mocked(createCharacter).mockRejectedValue(error);

      await expect(store.saveCharacter(characterInput)).rejects.toBe(error);
    });
  });

  it('passes deletes, joins and leaves straight to Firestore', () => {
    expect(store.deleteAccountData).toBe(deleteAccountData);
    expect(store.deleteGame).toBe(deleteGame);
    expect(store.deleteCharacter).toBe(deleteCharacter);
    expect(store.joinGame).toBe(joinGame);
    expect(store.leaveGame).toBe(removeCharacterFromGame);
  });
});
