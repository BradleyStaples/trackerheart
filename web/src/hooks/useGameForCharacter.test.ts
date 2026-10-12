import {renderHook} from '@testing-library/react';
import {subscribeToGameForCharacter} from '../utils/firestore';
import type {Game} from '../utils/types';
import useGameForCharacter from './useGameForCharacter';

jest.mock('../utils/firestore', () => ({
  subscribeToGameForCharacter: jest.fn(),
}));

const game: Game = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

describe('useGameForCharacter', () => {
  it("follows the Character's Game, or null when it isn't in one", () => {
    jest
      .mocked(subscribeToGameForCharacter)
      .mockImplementation((characterId, onGame) => {
        onGame(characterId === 'inGame' ? game : null);
        return jest.fn();
      });

    expect(renderHook(() => useGameForCharacter('inGame')).result.current).toBe(
      game,
    );
    expect(
      renderHook(() => useGameForCharacter('notInGame')).result.current,
    ).toBeNull();
  });

  it('is undefined while loading', () => {
    jest.mocked(subscribeToGameForCharacter).mockReturnValue(jest.fn());

    expect(
      renderHook(() => useGameForCharacter('inGame')).result.current,
    ).toBeUndefined();
  });
});
