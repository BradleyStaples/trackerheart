import {renderHook} from '@testing-library/react';
import {subscribeToCharactersInGame} from '../utils/firestore';
import type {Character} from '../utils/types';
import useCharactersInGame from './useCharactersInGame';

jest.mock('../utils/firestore', () => ({
  subscribeToCharactersInGame: jest.fn(),
}));

const character: Character = {
  id: 'char1',
  name: 'Ember',
  playerName: 'Sam',
  hope: 2,
  stress: 1,
  maxStress: 6,
  hitPoints: 0,
  maxHitPoints: 6,
  armorSlots: 0,
  maxArmorSlots: 3,
  ownerUid: 'player',
};

describe('useCharactersInGame', () => {
  it("follows the Game's Characters", () => {
    jest
      .mocked(subscribeToCharactersInGame)
      .mockImplementation((gameId, onCharacters) => {
        onCharacters([character]);
        return jest.fn();
      });

    expect(
      renderHook(() => useCharactersInGame('game1')).result.current,
    ).toEqual([character]);
  });

  it('is the same empty list on every render while loading', () => {
    jest.mocked(subscribeToCharactersInGame).mockReturnValue(jest.fn());
    const {result, rerender} = renderHook(() => useCharactersInGame('game1'));
    const first = result.current;

    rerender();
    expect(first).toEqual([]);
    expect(result.current).toBe(first);
  });
});
