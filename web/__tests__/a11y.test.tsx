import {act, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import axe from 'axe-core';
import type {NextRouter} from 'next/router';
import useAuth from '../src/hooks/useAuth';
import useCharacter from '../src/hooks/useCharacter';
import useCharactersInGame from '../src/hooks/useCharactersInGame';
import useGame from '../src/hooks/useGame';
import useGameForCharacter from '../src/hooks/useGameForCharacter';
import CharacterPage from '../src/pages/characters/[id]';
import NewCharacterPage from '../src/pages/characters/new';
import GamePage from '../src/pages/games/[id]';
import NewGamePage from '../src/pages/games/new';
import HowToPlayPage from '../src/pages/how-to-play';
import HomePage from '../src/pages/index';
import LicensePage from '../src/pages/license';
import PrivacyPage from '../src/pages/privacy';
import AccountPage from '../src/pages/account';
import {deleteAccount, linkProvider, signInWithGoogle} from '../src/utils/auth';
import type {Character, Game} from '../src/utils/types';

// Runs axe-core against every page, in each state it can show, so markup and
// ARIA regressions fail the build. jsdom can't compute colors, so contrast is
// checked by hand (see docs/web-accessibility-audit.md).

const router = {
  query: {} as NextRouter['query'],
  pathname: '/',
  asPath: '/',
  replace: jest.fn(() => Promise.resolve(true)),
  push: jest.fn(() => Promise.resolve(true)),
  beforePopState: jest.fn(),
  events: {on: jest.fn(), off: jest.fn()},
};
jest.mock('next/router', () => ({useRouter: () => router}));

const game: Game = {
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
  hitPoints: 3,
  maxHitPoints: 6,
  armorSlots: 0,
  maxArmorSlots: 3,
  ownerUid: 'player',
};

const store = {
  getGames: jest.fn(() => Promise.resolve([game])),
  getCharacters: jest.fn(() => Promise.resolve([character])),
  saveGame: jest.fn(),
  saveCharacter: jest.fn(),
  deleteGame: jest.fn(),
  deleteCharacter: jest.fn(),
  joinGame: jest.fn(),
  leaveGame: jest.fn(),
  deleteAccountData: jest.fn(),
};
jest.mock('../src/hooks/useDataStore', () => ({
  __esModule: true,
  default: () => store,
}));
jest.mock('../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../src/utils/auth', () => {
  // the real module loads Firebase, so its constants are copied here
  return {
    AUTH_PROVIDERS: ['apple', 'google'],
    PROVIDER_LABELS: {apple: 'Apple', google: 'Google'},
    signInWithApple: jest.fn(),
    signInWithGoogle: jest.fn(),
    linkProvider: jest.fn(),
    signOut: jest.fn(),
    deleteAccount: jest.fn(),
  };
});
jest.mock('../src/hooks/useGame', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../src/hooks/useCharacter', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../src/hooks/useGameForCharacter', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../src/hooks/useCharactersInGame', () => ({
  __esModule: true,
  default: jest.fn(),
}));

beforeEach(() => {
  router.query = {id: 'x'};
  jest
    .mocked(useAuth)
    .mockReturnValue({
      status: 'signedIn',
      uid: 'user1',
      providers: ['google'],
      email: 'rowan@example.com',
    });
  jest.mocked(useGame).mockReturnValue(game);
  jest.mocked(useCharacter).mockReturnValue(character);
  jest.mocked(useGameForCharacter).mockReturnValue(null);
  jest.mocked(useCharactersInGame).mockReturnValue([]);
  store.getGames.mockResolvedValue([game]);
  store.getCharacters.mockResolvedValue([character]);
});

async function expectNoAxeViolations() {
  const results = await axe.run(
    {
      // the pages render into body; <html lang> and <title> come from
      // _document.tsx and _app.tsx, which only Next.js renders
      include: [['body']],
      // Floating UI's focus guards around an open dialog become nameless
      // role="button" spans in Safari, deliberately, for VoiceOver; jsdom
      // reports itself as Safari
      exclude: [['[data-floating-ui-focus-guard]']],
    },
    {rules: {'color-contrast': {enabled: false}}},
  );
  const violations = results.violations.map(
    (violation) =>
      `${violation.id}: ${violation.help}\n` +
      violation.nodes.map((node) => `  ${node.target.join(' ')}`).join('\n'),
  );
  expect(violations).toEqual([]);
}

// lets the lists on Home and other effects settle before checking
async function renderPage(page: React.ReactElement) {
  render(page);
  await act(async () => {});
}

describe('accessibility (axe-core)', () => {
  describe('Home', () => {
    it('with Games and Characters', async () => {
      await renderPage(<HomePage />);
      await screen.findByRole('link', {name: game.name});

      await expectNoAxeViolations();
    });

    it('with none', async () => {
      store.getGames.mockResolvedValue([]);
      store.getCharacters.mockResolvedValue([]);
      await renderPage(<HomePage />);

      await expectNoAxeViolations();
    });

    it('before the sign-in state is known', async () => {
      jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
      await renderPage(<HomePage />);

      await expectNoAxeViolations();
    });

    it('signed out', async () => {
      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      await renderPage(<HomePage />);
      expect(
        screen.getByRole('button', {name: 'Sign in with Apple'}),
      ).toBeVisible();

      await expectNoAxeViolations();
    });

    it('signed out, showing a sign-in error', async () => {
      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      jest
        .mocked(signInWithGoogle)
        .mockResolvedValue({
          status: 'error',
          message: 'Unable to sign in, please try again.',
        });
      await renderPage(<HomePage />);
      await userEvent.click(
        screen.getByRole('button', {name: 'Sign in with Google'}),
      );
      await screen.findByTestId('flowbite-toast');

      await expectNoAxeViolations();
    });
  });

  describe('Account', () => {
    it('with one provider linked, offering the other', async () => {
      await renderPage(<AccountPage />);
      expect(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      ).toBeVisible();

      await expectNoAxeViolations();
    });

    it('with both providers linked', async () => {
      jest
        .mocked(useAuth)
        .mockReturnValue({
          status: 'signedIn',
          uid: 'user1',
          providers: ['apple', 'google'],
          email: 'rowan@example.com',
        });
      await renderPage(<AccountPage />);

      await expectNoAxeViolations();
    });

    it('before the sign-in state is known', async () => {
      jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
      await renderPage(<AccountPage />);

      await expectNoAxeViolations();
    });

    it('showing a linked toast', async () => {
      jest.mocked(linkProvider).mockResolvedValue({status: 'success'});
      await renderPage(<AccountPage />);
      await userEvent.click(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      );
      await screen.findByTestId('flowbite-toast');

      await expectNoAxeViolations();
    });

    it('with the Delete Account dialog open', async () => {
      await renderPage(<AccountPage />);
      await userEvent.click(
        screen.getByRole('button', {name: 'Delete Account'}),
      );
      await waitFor(() =>
        expect(screen.getByRole('button', {name: 'Cancel'})).toHaveFocus(),
      );

      await expectNoAxeViolations();
    });

    it('showing a delete error', async () => {
      jest
        .mocked(deleteAccount)
        .mockResolvedValue({
          status: 'error',
          message: 'Error deleting, please try again.',
        });
      await renderPage(<AccountPage />);
      await userEvent.click(
        screen.getByRole('button', {name: 'Delete Account'}),
      );
      await userEvent.click(
        await screen.findByRole('button', {name: 'Delete'}),
      );
      await screen.findByTestId('flowbite-toast');

      await expectNoAxeViolations();
    });
  });

  it('License & Credits', async () => {
    await renderPage(<LicensePage />);

    await expectNoAxeViolations();
  });

  it('Privacy Policy', async () => {
    await renderPage(<PrivacyPage />);

    await expectNoAxeViolations();
  });

  it('How To Play', async () => {
    await renderPage(<HowToPlayPage />);

    await expectNoAxeViolations();
  });

  describe('Game', () => {
    it('new', async () => {
      await renderPage(<NewGamePage />);

      await expectNoAxeViolations();
    });

    it.each([
      ['new', <NewGamePage key='new' />],
      ['existing', <GamePage key='existing' />],
    ])('%s, signed out', async (_, page) => {
      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      await renderPage(page);
      expect(
        screen.getByRole('button', {name: 'Sign in with Google'}),
      ).toBeVisible();

      await expectNoAxeViolations();
    });

    it('with Characters', async () => {
      jest
        .mocked(useCharactersInGame)
        .mockReturnValue([character, {...character, id: 'char2', name: 'Bo'}]);
      await renderPage(<GamePage />);

      await expectNoAxeViolations();
    });

    it.each([
      ['loading', undefined],
      ['not found', null],
    ])('%s', async (_, value) => {
      jest.mocked(useGame).mockReturnValue(value);
      await renderPage(<GamePage />);

      await expectNoAxeViolations();
    });

    it('showing a toast', async () => {
      router.query = {id: 'x', saved: '1'};
      await renderPage(<GamePage />);
      expect(screen.getByTestId('flowbite-toast')).toHaveTextContent(
        'Game saved.',
      );

      await expectNoAxeViolations();
    });

    it('with the Delete dialog open', async () => {
      await renderPage(<GamePage />);
      await userEvent.click(screen.getByRole('button', {name: 'Delete'}));
      await waitFor(() =>
        expect(screen.getByRole('button', {name: 'Cancel'})).toHaveFocus(),
      );

      await expectNoAxeViolations();
    });
  });

  describe('Character', () => {
    it('new', async () => {
      await renderPage(<NewCharacterPage />);

      await expectNoAxeViolations();
    });

    it.each([
      ['new', <NewCharacterPage key='new' />],
      ['existing', <CharacterPage key='existing' />],
    ])('%s, signed out', async (_, page) => {
      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      await renderPage(page);
      expect(
        screen.getByRole('button', {name: 'Sign in with Apple'}),
      ).toBeVisible();

      await expectNoAxeViolations();
    });

    it('in a Game', async () => {
      jest.mocked(useGameForCharacter).mockReturnValue(game);
      await renderPage(<CharacterPage />);

      await expectNoAxeViolations();
    });

    it('not in a Game, with the Join form', async () => {
      await renderPage(<CharacterPage />);
      expect(screen.getByRole('heading', {name: 'Join a Game'})).toBeVisible();

      await expectNoAxeViolations();
    });

    it.each([
      ['loading', undefined],
      ['not found', null],
    ])('%s', async (_, value) => {
      jest.mocked(useCharacter).mockReturnValue(value);
      await renderPage(<CharacterPage />);

      await expectNoAxeViolations();
    });
  });
});
