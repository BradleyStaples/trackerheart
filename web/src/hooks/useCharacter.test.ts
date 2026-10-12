import {renderHook} from '@testing-library/react';
import {subscribeToOwnedCharacter} from '../utils/firestore';
import type {Character} from '../utils/types';
import useCharacter from './useCharacter';

jest.mock('../utils/firestore', () => ({subscribeToOwnedCharacter: jest.fn()}));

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

describe('useCharacter', () => {
  it("follows the user's Character", () => {
    jest
      .mocked(subscribeToOwnedCharacter)
      .mockImplementation((id, onCharacter) => {
        onCharacter(id === character.id ? character : null);
        return jest.fn();
      });

    expect(renderHook(() => useCharacter('char1')).result.current).toBe(
      character,
    );
    expect(renderHook(() => useCharacter('other')).result.current).toBeNull();
  });

  it('is undefined while loading', () => {
    jest.mocked(subscribeToOwnedCharacter).mockReturnValue(jest.fn());

    expect(
      renderHook(() => useCharacter('char1')).result.current,
    ).toBeUndefined();
  });
});
