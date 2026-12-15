import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import useDataStore from '../hooks/useDataStore';
import type {Game} from '../utils/types';
import JoinGame from './JoinGame';

// A toast's visible text is hidden from screen readers; this finds the copy
// in its live region, which is what's announced.
const announced = {ignore: '[aria-hidden="true"]'};

jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));

const game: Game = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

let joinGame: jest.Mock;

beforeEach(() => {
  joinGame = jest.fn();
  jest
    .mocked(useDataStore)
    .mockReturnValue({joinGame} as unknown as ReturnType<typeof useDataStore>);
});

async function join(code: string) {
  await userEvent.type(
    screen.getByRole('textbox', {name: 'Invite Code:'}),
    code,
  );
  await userEvent.click(screen.getByRole('button', {name: 'Join Game'}));
}

describe('JoinGame', () => {
  describe('Invite Code field', () => {
    it('is required', () => {
      render(<JoinGame characterId='char1' />);

      expect(
        screen.getByRole('textbox', {name: 'Invite Code:'}),
      ).toBeRequired();
      // marked for sighted users; screen readers hear it from the attribute
      expect(screen.getByText('(required)')).toHaveAttribute(
        'aria-hidden',
        'true',
      );
    });

    it('describes the expected format', () => {
      render(<JoinGame characterId='char1' />);

      expect(
        screen.getByRole('textbox', {name: 'Invite Code:'}),
      ).toHaveAttribute('title', 'Enter the 6-character Invite Code.');
    });

    // Browsers match the pattern against the whole value.
    function matchesPattern(value: string) {
      render(<JoinGame characterId='char1' />);
      const pattern = screen
        .getByRole('textbox', {name: 'Invite Code:'})
        .getAttribute('pattern');
      return new RegExp(`^(?:${pattern})$`).test(value);
    }

    it.each(['ABC123', 'abc123', 'A B C 1 2 3', ' abc 123 '])(
      'accepts %p',
      (value) => {
        expect(matchesPattern(value)).toBe(true);
      },
    );

    it.each(['', 'ABC12', 'ABC1234', 'ABC-12', 'ÄBC123'])(
      'rejects %p',
      (value) => {
        expect(matchesPattern(value)).toBe(false);
      },
    );
  });

  it('joins with the Invite Code as typed', async () => {
    joinGame.mockResolvedValue(game);
    render(<JoinGame characterId='char1' />);

    await join('abc 123');
    expect(joinGame).toHaveBeenCalledWith('char1', 'abc 123');
    for (const alert of screen.getAllByRole('alert')) {
      expect(alert).toBeEmptyDOMElement();
    }
  });

  it('shows that it is joining', async () => {
    joinGame.mockReturnValue(new Promise(() => {}));
    render(<JoinGame characterId='char1' />);

    await join('ABC123');
    expect(
      screen.getByRole('button', {name: 'Joining...'}),
    ).toBeInTheDocument();
  });

  it('reports when no Game has the Invite Code', async () => {
    joinGame.mockResolvedValue(undefined);
    render(<JoinGame characterId='char1' />);

    await join('ZZZ999');
    expect(
      await screen.findByText('No Game found with that Share Code.', announced),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', {name: 'Join Game'})).toBeInTheDocument();
  });

  it('reports errors', async () => {
    const consoleError = jest
      .spyOn(console, 'error')
      .mockImplementation(() => {});
    joinGame.mockRejectedValue(new Error('offline'));
    render(<JoinGame characterId='char1' />);

    await join('ABC123');
    expect(
      await screen.findByText(
        'Unable to join this Game. Please try again.',
        announced,
      ),
    ).toBeInTheDocument();
    expect(consoleError).toHaveBeenCalled();
    consoleError.mockRestore();
  });
});
