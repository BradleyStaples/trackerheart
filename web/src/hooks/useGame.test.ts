import {renderHook} from '@testing-library/react';
import {subscribeToOwnedGame} from '../utils/firestore';
import type {Game} from '../utils/types';
import useGame from './useGame';

jest.mock('../utils/firestore', () => ({subscribeToOwnedGame: jest.fn()}));

const game: Game = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

describe('useGame', () => {
  it("follows the user's Game", () => {
    jest.mocked(subscribeToOwnedGame).mockImplementation((id, onGame) => {
      onGame(id === game.id ? game : null);
      return jest.fn();
    });

    expect(renderHook(() => useGame('game1')).result.current).toBe(game);
    expect(renderHook(() => useGame('other')).result.current).toBeNull();
  });

  it('is undefined while loading', () => {
    jest.mocked(subscribeToOwnedGame).mockReturnValue(jest.fn());

    expect(renderHook(() => useGame('game1')).result.current).toBeUndefined();
  });
});
