import {render, screen, within} from '@testing-library/react';
import userEvent, {type UserEvent} from '@testing-library/user-event';
import {useRouter, type NextRouter} from 'next/router';
import useDataStore from '../hooks/useDataStore';
import useGameForCharacter from '../hooks/useGameForCharacter';
import type {Character as CharacterType, Game} from '../utils/types';
import Character from './Character';

// A toast's visible text is hidden from screen readers; this finds the copy
// in its live region, which is what's announced.
const announced = {ignore: '[aria-hidden="true"]'};

jest.mock('next/router', () => ({useRouter: jest.fn()}));
jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../hooks/useGameForCharacter', () => ({
  __esModule: true,
  default: jest.fn(),
}));

const character: CharacterType = {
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

const game: Game = {
  id: 'game1',
  name: 'The Sunken Keep',
  gameMasterName: 'Robin',
  fear: 3,
  shareCode: 'ABC123',
  ownerUid: 'gm',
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
let store: {
  saveCharacter: jest.Mock;
  deleteCharacter: jest.Mock;
  joinGame: jest.Mock;
  leaveGame: jest.Mock;
};
let user: UserEvent;

beforeEach(() => {
  router = {
    query: {},
    pathname: '/characters/[id]',
    asPath: '/characters/char1',
    replace: jest.fn().mockResolvedValue(true),
    push: jest.fn().mockResolvedValue(true),
    beforePopState: jest.fn(),
    events: {on: jest.fn(), off: jest.fn()},
  };
  jest.mocked(useRouter).mockReturnValue(router as unknown as NextRouter);
  store = {
    saveCharacter: jest.fn(),
    deleteCharacter: jest.fn(),
    joinGame: jest.fn(),
    leaveGame: jest.fn(),
  };
  jest
    .mocked(useDataStore)
    .mockReturnValue(store as unknown as ReturnType<typeof useDataStore>);
  jest.mocked(useGameForCharacter).mockReturnValue(null);
  user = userEvent.setup();
});

const nameField = () => screen.getByRole('textbox', {name: 'Character name:'});
const playerField = () => screen.getByRole('textbox', {name: 'Player name:'});
const saveButton = () => screen.getByRole('button', {name: 'Save'});
const resource = (label: string) =>
  within(screen.getByRole('radiogroup', {name: label}));
const icon = (label: string, value: number) =>
  resource(label).getByRole('radio', {name: String(value)});
const maxPicker = (label: string) =>
  screen.getByRole('combobox', {name: `Max ${label}`});

async function replaceText(field: HTMLElement, text: string) {
  await user.clear(field);
  await user.type(field, text);
}

describe('Character', () => {
  describe('new Character', () => {
    it('starts empty, with only Save and no Game', () => {
      render(<Character character={undefined} />);

      expect(nameField()).toHaveValue('');
      expect(playerField()).toHaveValue('');
      for (const label of ['Hope', 'Hit Points', 'Stress', 'Armor Slots']) {
        expect(icon(label, 0)).toBeChecked();
      }
      expect(
        screen.queryByRole('button', {name: 'Delete'}),
      ).not.toBeInTheDocument();
      expect(saveButton()).toBeEnabled();
      // only saved Characters can join Games
      expect(screen.queryByText('Join a Game')).not.toBeInTheDocument();
    });

    it('requires both names', () => {
      render(<Character character={undefined} />);

      expect(nameField()).toBeRequired();
      expect(playerField()).toBeRequired();
    });

    it('creates the Character with trimmed names, then opens it in place of the form', async () => {
      store.saveCharacter.mockResolvedValue('newChar');
      render(<Character character={undefined} />);

      await user.type(nameField(), ' Ember ');
      await user.type(playerField(), 'Sam ');
      await user.click(icon('Hope', 3));
      await user.selectOptions(maxPicker('Stress'), '6');
      await user.click(icon('Stress', 2));
      await user.click(saveButton());

      expect(store.saveCharacter).toHaveBeenCalledWith({
        id: undefined,
        name: 'Ember',
        playerName: 'Sam',
        hope: 3,
        hitPoints: 0,
        maxHitPoints: 0,
        stress: 2,
        maxStress: 6,
        armorSlots: 0,
        maxArmorSlots: 0,
      });
      expect(router.replace).toHaveBeenCalledWith(
        '/characters/newChar?saved=1',
      );
    });
  });

  describe('existing Character', () => {
    it('shows the saved Character', () => {
      render(<Character character={character} />);

      expect(nameField()).toHaveValue('Ember');
      expect(playerField()).toHaveValue('Sam');
      expect(icon('Hope', 2)).toBeChecked();
      expect(icon('Hit Points', 4)).toBeChecked();
      expect(maxPicker('Hit Points')).toHaveValue('7');
      expect(icon('Stress', 1)).toBeChecked();
      expect(maxPicker('Stress')).toHaveValue('6');
      expect(icon('Armor Slots', 0)).toBeChecked();
      expect(maxPicker('Armor Slots')).toHaveValue('3');
    });

    it('shows "Character saved." after being created', () => {
      router.query = {id: 'char1', saved: '1'};
      render(<Character character={character} />);

      expect(
        screen.getByText('Character saved.', announced),
      ).toBeInTheDocument();
    });

    describe('resources', () => {
      it('offers Hope from 0 to 6', () => {
        render(<Character character={character} />);

        expect(resource('Hope').getAllByRole('radio')).toHaveLength(7);
        expect(
          screen.queryByRole('combobox', {name: 'Max Hope'}),
        ).not.toBeInTheDocument();
      });

      it('disables icons beyond Max', () => {
        render(<Character character={character} />);

        expect(icon('Hit Points', 7)).toBeEnabled();
        expect(icon('Hit Points', 8)).toBeDisabled();
        expect(icon('Hit Points', 12)).toBeDisabled();
      });

      it('lowers the marked count when Max goes below it', async () => {
        render(<Character character={character} />);

        await user.selectOptions(maxPicker('Hit Points'), '2');
        expect(icon('Hit Points', 2)).toBeChecked();
        expect(icon('Hit Points', 3)).toBeDisabled();
      });

      it('keeps the marked count when Max goes up', async () => {
        render(<Character character={character} />);

        await user.selectOptions(maxPicker('Hit Points'), '12');
        expect(icon('Hit Points', 4)).toBeChecked();
        expect(icon('Hit Points', 12)).toBeEnabled();
      });
    });

    describe('Save', () => {
      it('is disabled until the form changes', async () => {
        render(<Character character={character} />);
        expect(saveButton()).toBeDisabled();

        await user.click(icon('Hope', 6));
        expect(saveButton()).toBeEnabled();

        await user.click(icon('Hope', 2));
        expect(saveButton()).toBeDisabled();
      });

      it("doesn't count spaces added around the names", async () => {
        render(<Character character={character} />);

        await user.type(nameField(), '  ');
        await user.type(playerField(), ' ');
        expect(saveButton()).toBeDisabled();
      });

      it('updates the Character, shows "Character saved." and the trimmed names', async () => {
        store.saveCharacter.mockResolvedValue('char1');
        render(<Character character={character} />);

        await replaceText(playerField(), ' Alex ');
        await user.click(icon('Armor Slots', 3));
        await user.click(saveButton());

        expect(store.saveCharacter).toHaveBeenCalledWith({
          id: 'char1',
          name: 'Ember',
          playerName: 'Alex',
          hope: 2,
          hitPoints: 4,
          maxHitPoints: 7,
          stress: 1,
          maxStress: 6,
          armorSlots: 3,
          maxArmorSlots: 3,
        });
        expect(
          await screen.findByText('Character saved.', announced),
        ).toBeInTheDocument();
        expect(playerField()).toHaveValue('Alex');
        expect(router.replace).not.toHaveBeenCalled();
      });

      it('reports errors saving', async () => {
        const consoleError = jest
          .spyOn(console, 'error')
          .mockImplementation(() => {});
        store.saveCharacter.mockRejectedValue(new Error('denied'));
        render(<Character character={character} />);

        await user.click(icon('Hope', 6));
        await user.click(saveButton());
        expect(
          await screen.findByText('Error saving, please try again.', announced),
        ).toBeInTheDocument();
        expect(saveButton()).toBeEnabled();
        consoleError.mockRestore();
      });
    });

    describe('Delete', () => {
      async function confirmDelete() {
        await user.click(screen.getByRole('button', {name: 'Delete'}));
        const dialog = screen.getByRole('dialog', {name: 'Delete Character'});
        expect(
          within(dialog).getByText(
            'Are you sure you want to delete Ember? This cannot be undone.',
          ),
        ).toBeInTheDocument();
        await user.click(within(dialog).getByRole('button', {name: 'Delete'}));
      }

      it('deletes the Character after confirming, then goes Home in place of the Character', async () => {
        store.deleteCharacter.mockResolvedValue(undefined);
        render(<Character character={character} />);

        await confirmDelete();
        expect(store.deleteCharacter).toHaveBeenCalledWith('char1');
        expect(router.replace).toHaveBeenCalledWith('/');
      });

      it('reports errors deleting', async () => {
        const consoleError = jest
          .spyOn(console, 'error')
          .mockImplementation(() => {});
        store.deleteCharacter.mockRejectedValue(new Error('denied'));
        render(<Character character={character} />);

        await confirmDelete();
        expect(
          await screen.findByText(
            'Error deleting, please try again.',
            announced,
          ),
        ).toBeInTheDocument();
        consoleError.mockRestore();
      });
    });
  });

  describe("the Character's Game", () => {
    it('shows nothing while loading', () => {
      jest.mocked(useGameForCharacter).mockReturnValue(undefined);
      render(<Character character={character} />);

      expect(screen.queryByText('Join a Game')).not.toBeInTheDocument();
      expect(
        screen.queryByText(/This character is part of/),
      ).not.toBeInTheDocument();
    });

    it('offers to join a Game when not in one', () => {
      render(<Character character={character} />);

      expect(screen.getByText('Join a Game')).toBeInTheDocument();
      expect(
        screen.getByRole('button', {name: 'Join Game'}),
      ).toBeInTheDocument();
      expect(useGameForCharacter).toHaveBeenLastCalledWith('char1');
    });

    describe('when in a Game', () => {
      beforeEach(() => {
        jest.mocked(useGameForCharacter).mockReturnValue(game);
      });

      it("names the Game and its GM and shows the GM's Fear, read-only", () => {
        render(<Character character={character} />);

        expect(
          screen.getByRole('heading', {
            name: 'This character is part of The Sunken Keep by Robin',
          }),
        ).toBeInTheDocument();
        expect(
          screen.getByRole('img', {name: 'Fear: 3 of 12'}),
        ).toBeInTheDocument();
        expect(
          screen.queryByRole('radiogroup', {name: 'Fear'}),
        ).not.toBeInTheDocument();
        expect(screen.queryByText('Join a Game')).not.toBeInTheDocument();
      });

      it('leaves the Game after confirming', async () => {
        store.leaveGame.mockResolvedValue(undefined);
        render(<Character character={character} />);

        await user.click(screen.getByRole('button', {name: 'Leave Game'}));
        const dialog = screen.getByRole('dialog', {name: 'Leave Game'});
        expect(
          within(dialog).getByText('Leave The Sunken Keep?'),
        ).toBeInTheDocument();
        await user.click(within(dialog).getByRole('button', {name: 'Leave'}));
        expect(store.leaveGame).toHaveBeenCalledWith('char1');
      });
    });
  });
});
