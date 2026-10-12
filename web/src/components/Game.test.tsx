import {act, render, screen, within} from '@testing-library/react';
import userEvent, {type UserEvent} from '@testing-library/user-event';
import {useRouter, type NextRouter} from 'next/router';
import useCharactersInGame from '../hooks/useCharactersInGame';
import useDataStore from '../hooks/useDataStore';
import type {Character, Game as GameType} from '../utils/types';
import Game from './Game';

// A toast's visible text is hidden from screen readers; this finds the copy
// in its live region, which is what's announced.
const announced = {ignore: '[aria-hidden="true"]'};

jest.mock('next/router', () => ({useRouter: jest.fn()}));
jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../hooks/useCharactersInGame', () => ({
  __esModule: true,
  default: jest.fn(),
}));

const game: GameType = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
};

const character: Character = {
  id: 'char1',
  name: 'Ember',
  playerName: 'Sam',
  hope: 2,
  stress: 1,
  maxStress: 6,
  hitPoints: 4,
  maxHitPoints: 7,
  armorSlots: 0,
  maxArmorSlots: 3,
  ownerUid: 'player',
};

let router: {
  query: NextRouter['query'];
  pathname: string;
  asPath: string;
  replace: jest.Mock;
  push: jest.Mock;
  beforePopState: jest.Mock;
  events: {on: jest.Mock; off: jest.Mock};
};
let store: {saveGame: jest.Mock; deleteGame: jest.Mock; leaveGame: jest.Mock};
let user: UserEvent;

beforeEach(() => {
  router = {
    query: {},
    pathname: '/games/[id]',
    asPath: '/games/game1',
    replace: jest.fn().mockResolvedValue(true),
    push: jest.fn().mockResolvedValue(true),
    beforePopState: jest.fn(),
    events: {on: jest.fn(), off: jest.fn()},
  };
  jest.mocked(useRouter).mockReturnValue(router as unknown as NextRouter);
  store = {saveGame: jest.fn(), deleteGame: jest.fn(), leaveGame: jest.fn()};
  jest
    .mocked(useDataStore)
    .mockReturnValue(store as unknown as ReturnType<typeof useDataStore>);
  jest.mocked(useCharactersInGame).mockReturnValue([]);
  user = userEvent.setup();
});

const nameField = () => screen.getByRole('textbox', {name: 'Game name:'});
const gmField = () => screen.getByRole('textbox', {name: 'GM name:'});
const saveButton = () => screen.getByRole('button', {name: 'Save'});
const fear = (value: number) =>
  within(screen.getByRole('radiogroup', {name: 'Fear'})).getByRole('radio', {
    name: String(value),
  });

async function replaceText(field: HTMLElement, text: string) {
  await user.clear(field);
  await user.type(field, text);
}

describe('Game', () => {
  describe('new Game', () => {
    it('starts empty, at 0 Fear, with only Save', () => {
      render(<Game game={undefined} />);

      expect(nameField()).toHaveValue('');
      expect(gmField()).toHaveValue('');
      expect(fear(0)).toBeChecked();
      expect(screen.queryByLabelText('Invite Code:')).not.toBeInTheDocument();
      expect(
        screen.queryByRole('button', {name: 'Delete'}),
      ).not.toBeInTheDocument();
      expect(saveButton()).toBeEnabled();
    });

    it('requires both names', () => {
      render(<Game game={undefined} />);

      expect(nameField()).toBeRequired();
      expect(gmField()).toBeRequired();
    });

    it('creates the Game with trimmed names, then opens it in place of the form', async () => {
      store.saveGame.mockResolvedValue('newGame');
      render(<Game game={undefined} />);

      await user.type(nameField(), '  Ashfall ');
      await user.type(gmField(), 'Robin  ');
      await user.click(fear(2));
      await user.click(saveButton());

      expect(store.saveGame).toHaveBeenCalledWith({
        id: undefined,
        name: 'Ashfall',
        gameMasterName: 'Robin',
        fear: 2,
      });
      expect(router.replace).toHaveBeenCalledWith('/games/newGame?saved=1');
    });

    it('reports errors saving', async () => {
      const consoleError = jest
        .spyOn(console, 'error')
        .mockImplementation(() => {});
      store.saveGame.mockRejectedValue(new Error('denied'));
      render(<Game game={undefined} />);

      await user.type(nameField(), 'Ashfall');
      await user.type(gmField(), 'Robin');
      await user.click(saveButton());

      expect(
        await screen.findByText('Error saving, please try again.', announced),
      ).toBeInTheDocument();
      expect(router.replace).not.toHaveBeenCalled();
      consoleError.mockRestore();
    });
  });

  describe('existing Game', () => {
    it('shows the saved Game', () => {
      render(<Game game={game} />);

      expect(nameField()).toHaveValue('The Sunken Keep');
      expect(gmField()).toHaveValue('Robin');
      expect(fear(3)).toBeChecked();
    });

    it('shows "Game saved." after being created', () => {
      router.query = {id: 'game1', saved: '1'};
      render(<Game game={game} />);

      expect(screen.getByText('Game saved.', announced)).toBeInTheDocument();
    });

    describe('Invite Code', () => {
      it('is read-only, with spaces between the characters', () => {
        render(<Game game={game} />);

        const field = screen.getByLabelText('Invite Code:');
        expect(field).toHaveValue('A B C 1 2 3');
        expect(field).toHaveAttribute('readonly');
      });

      it('labels only the field, with Copy outside the label', () => {
        render(<Game game={game} />);

        expect(screen.getByRole('textbox', {name: 'Invite Code:'})).toBe(
          screen.getByLabelText('Invite Code:'),
        );
        expect(
          screen
            .getByRole('button', {name: 'Copy Invite Code'})
            .closest('label'),
        ).toBeNull();
      });

      it('copies without spaces', async () => {
        render(<Game game={game} />);
        const writeText = jest.spyOn(navigator.clipboard, 'writeText');

        await user.click(
          screen.getByRole('button', {name: 'Copy Invite Code'}),
        );
        expect(writeText).toHaveBeenCalledWith('ABC123');
        expect(
          await screen.findByText('Invite Code copied.', announced),
        ).toBeInTheDocument();
      });

      it('reports errors copying', async () => {
        const consoleError = jest
          .spyOn(console, 'error')
          .mockImplementation(() => {});
        render(<Game game={game} />);
        jest
          .spyOn(navigator.clipboard, 'writeText')
          .mockRejectedValue(new Error('denied'));

        await user.click(
          screen.getByRole('button', {name: 'Copy Invite Code'}),
        );
        expect(
          await screen.findByText(
            'Unable to copy, please try again.',
            announced,
          ),
        ).toBeInTheDocument();
        consoleError.mockRestore();
      });
    });

    describe('Save', () => {
      it('is disabled until the form changes', async () => {
        render(<Game game={game} />);
        expect(saveButton()).toBeDisabled();

        await user.click(fear(5));
        expect(saveButton()).toBeEnabled();

        await user.click(fear(3));
        expect(saveButton()).toBeDisabled();
      });

      it("doesn't count spaces added around the names", async () => {
        render(<Game game={game} />);

        await user.type(nameField(), '  ');
        await user.type(gmField(), ' ');
        expect(saveButton()).toBeDisabled();
      });

      it('updates the Game, shows "Game saved." and the trimmed names', async () => {
        store.saveGame.mockResolvedValue('game1');
        const {rerender} = render(<Game game={game} />);

        await replaceText(nameField(), ' Ashfall ');
        await user.click(fear(5));
        await user.click(saveButton());

        expect(store.saveGame).toHaveBeenCalledWith({
          id: 'game1',
          name: 'Ashfall',
          gameMasterName: 'Robin',
          fear: 5,
        });
        expect(
          await screen.findByText('Game saved.', announced),
        ).toBeInTheDocument();
        expect(nameField()).toHaveValue('Ashfall');
        expect(router.replace).not.toHaveBeenCalled();

        // the listener then delivers the saved Game
        rerender(<Game game={{...game, name: 'Ashfall', fear: 5}} />);
        expect(saveButton()).toBeDisabled();
      });

      it('is disabled while saving', async () => {
        store.saveGame.mockReturnValue(new Promise(() => {}));
        render(<Game game={game} />);

        await user.click(fear(5));
        await user.click(saveButton());
        expect(screen.getByRole('button', {name: 'Saving...'})).toBeDisabled();
        expect(store.saveGame).toHaveBeenCalledTimes(1);
      });

      it('reports errors saving and allows another try', async () => {
        const consoleError = jest
          .spyOn(console, 'error')
          .mockImplementation(() => {});
        store.saveGame.mockRejectedValue(new Error('denied'));
        render(<Game game={game} />);

        await user.click(fear(5));
        await user.click(saveButton());
        expect(
          await screen.findByText('Error saving, please try again.', announced),
        ).toBeInTheDocument();
        expect(saveButton()).toBeEnabled();
        consoleError.mockRestore();
      });
    });

    describe('changes saved elsewhere', () => {
      it('shows them when there are no unsaved edits', () => {
        const {rerender} = render(<Game game={game} />);

        rerender(<Game game={{...game, fear: 8}} />);
        expect(fear(8)).toBeChecked();
      });

      it('keeps unsaved edits', async () => {
        const {rerender} = render(<Game game={game} />);
        await replaceText(nameField(), 'Ashfall');

        rerender(<Game game={{...game, fear: 8}} />);
        expect(nameField()).toHaveValue('Ashfall');
        expect(fear(3)).toBeChecked();
      });
    });

    describe('Delete', () => {
      async function confirmDelete() {
        await user.click(screen.getByRole('button', {name: 'Delete'}));
        const dialog = screen.getByRole('dialog', {name: 'Delete Game'});
        expect(
          within(dialog).getByText(
            'Are you sure you want to delete The Sunken Keep? This cannot be undone.',
          ),
        ).toBeInTheDocument();
        await user.click(within(dialog).getByRole('button', {name: 'Delete'}));
      }

      it('deletes the Game after confirming, then goes Home in place of the Game', async () => {
        store.deleteGame.mockResolvedValue(undefined);
        render(<Game game={game} />);

        await confirmDelete();
        expect(store.deleteGame).toHaveBeenCalledWith('game1');
        expect(router.replace).toHaveBeenCalledWith('/');
      });

      it('reports errors deleting', async () => {
        const consoleError = jest
          .spyOn(console, 'error')
          .mockImplementation(() => {});
        store.deleteGame.mockRejectedValue(new Error('denied'));
        render(<Game game={game} />);

        await confirmDelete();
        expect(
          await screen.findByText(
            'Error deleting, please try again.',
            announced,
          ),
        ).toBeInTheDocument();
        expect(router.replace).not.toHaveBeenCalled();
        consoleError.mockRestore();
      });
    });

    describe('unsaved edits', () => {
      it('asks "Discard changes?", with Discard and Keep Editing, before Back', async () => {
        render(<Game game={game} />);
        await user.click(fear(5));

        const beforePopState = router.beforePopState.mock.lastCall![0];
        const pushState = jest
          .spyOn(window.history, 'pushState')
          .mockImplementation(() => {});
        act(() => {
          beforePopState({url: '/', as: '/', options: {}});
        });

        const dialog = screen.getByRole('dialog', {name: 'Unsaved Changes'});
        expect(
          within(dialog).getByText('Discard changes?'),
        ).toBeInTheDocument();
        expect(
          within(dialog).getByRole('button', {name: 'Discard'}),
        ).toBeInTheDocument();
        expect(
          within(dialog).getByRole('button', {name: 'Keep Editing'}),
        ).toBeInTheDocument();
        pushState.mockRestore();
      });
    });
  });

  describe('Characters in the Game', () => {
    it('is hidden when there are none', () => {
      render(<Game game={game} />);

      expect(screen.queryByText(/Characters in game/)).not.toBeInTheDocument();
    });

    it("lists each Character's name, player and resources, read-only", () => {
      jest
        .mocked(useCharactersInGame)
        .mockReturnValue([character, {...character, id: 'char2', name: 'Ash'}]);
      render(<Game game={game} />);

      expect(screen.getByText('Characters in game: 2')).toBeInTheDocument();
      const items = screen.getAllByRole('listitem');
      expect(items).toHaveLength(2);
      const first = within(items[0]);
      expect(first.getByText('Ember')).toBeInTheDocument();
      expect(items[0]).toHaveTextContent('(Sam)');
      expect(
        first.getByRole('img', {name: 'Hope: 2 of 6'}),
      ).toBeInTheDocument();
      expect(
        first.getByRole('img', {name: 'Hit Points: 4 of 7'}),
      ).toBeInTheDocument();
      expect(
        first.getByRole('img', {name: 'Stress: 1 of 6'}),
      ).toBeInTheDocument();
      expect(
        first.getByRole('img', {name: 'Armor Slots: 0 of 3'}),
      ).toBeInTheDocument();
      // only the Game's own Fear can be edited
      expect(screen.getAllByRole('radiogroup')).toHaveLength(1);
    });

    it('removes a Character after confirming', async () => {
      jest.mocked(useCharactersInGame).mockReturnValue([character]);
      store.leaveGame.mockResolvedValue(undefined);
      render(<Game game={game} />);

      await user.click(
        screen.getByRole('button', {name: 'Remove from Game (Ember)'}),
      );
      const dialog = screen.getByRole('dialog', {name: 'Remove from Game'});
      expect(
        within(dialog).getByText('Remove Ember from The Sunken Keep?'),
      ).toBeInTheDocument();
      await user.click(within(dialog).getByRole('button', {name: 'Leave'}));
      expect(store.leaveGame).toHaveBeenCalledWith('char1');
    });

    it('names each Remove from Game button after its Character, for screen readers', () => {
      jest
        .mocked(useCharactersInGame)
        .mockReturnValue([character, {...character, id: 'char2', name: 'Bo'}]);
      render(<Game game={game} />);

      expect(
        screen.getByRole('button', {name: 'Remove from Game (Ember)'}),
      ).toBeInTheDocument();
      expect(
        screen.getByRole('button', {name: 'Remove from Game (Bo)'}),
      ).toBeInTheDocument();
    });
  });
});
