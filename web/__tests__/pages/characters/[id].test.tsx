import {render, screen} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import {useState} from 'react';
import useAuth from '../../../src/hooks/useAuth';
import useCharacter from '../../../src/hooks/useCharacter';
import CharacterPage from '../../../src/pages/characters/[id]';
import type {Character} from '../../../src/utils/types';

// renders the title in place, and React moves it into document.head
jest.mock('next/head', () => ({
  __esModule: true,
  default: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

jest.mock('next/router', () => ({useRouter: jest.fn()}));
jest.mock('../../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
jest.mock('../../../src/components/SignIn', () => ({
  __esModule: true,
  default: () => <p>Sign-in panel</p>,
}));
jest.mock('../../../src/hooks/useCharacter', () => ({
  __esModule: true,
  default: jest.fn(),
}));
// Stands in for the form, which has its own tests. It keeps the name it was
// first given, like the form's draft, so a remount shows up as a new name.
jest.mock('../../../src/components/Character', () => ({
  __esModule: true,
  default: function CharacterForm({
    character,
  }: {
    character: Character | undefined;
  }) {
    const [name] = useState(character?.name);
    return <p>Form for {name}</p>;
  },
}));

const character: Character = {
  id: 'char1',
  name: 'Ember',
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

function mockQuery(query: NextRouter['query']) {
  jest.mocked(useRouter).mockReturnValue({query} as NextRouter);
}

describe('Character page', () => {
  beforeEach(() => {
    mockQuery({id: 'char1'});
    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'player',
        providers: ['apple'],
        email: null,
      });
  });

  it.each([
    ['signed out', 'signedOut'],
    ['the sign-in state is unknown', 'unknown'],
  ] as const)("doesn't follow the Character while %s", (_, status) => {
    jest.mocked(useAuth).mockReturnValue({status});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(useCharacter).toHaveBeenCalledWith(undefined);
    expect(screen.queryByText('Loading...')).not.toBeInTheDocument();
  });

  it('shows the sign-in panel in place of the Character while signed out', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(screen.getByText('Sign-in panel')).toBeInTheDocument();
    expect(document.title).toBe('Character | Trackerheart');
  });

  it('shows nothing in place of the Character while the state is unknown', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('follows the Character once the user signs in, staying on the page', () => {
    jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    const {rerender} = render(<CharacterPage />);

    jest
      .mocked(useAuth)
      .mockReturnValue({
        status: 'signedIn',
        uid: 'player',
        providers: ['google'],
        email: null,
      });
    jest.mocked(useCharacter).mockReturnValue(character);
    rerender(<CharacterPage />);

    expect(useCharacter).toHaveBeenLastCalledWith('char1');
    expect(screen.getByText('Form for Ember')).toBeInTheDocument();
    expect(screen.queryByText('Sign-in panel')).not.toBeInTheDocument();
  });

  it('follows the Character in the URL', () => {
    jest.mocked(useCharacter).mockReturnValue(character);
    render(<CharacterPage />);

    expect(useCharacter).toHaveBeenCalledWith('char1');
    expect(screen.getByText('Form for Ember')).toBeInTheDocument();
  });

  it('waits for the id while the router is still reading the URL', () => {
    mockQuery({});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(useCharacter).toHaveBeenCalledWith(undefined);
    expect(screen.getByText('Loading...')).toBeInTheDocument();
  });

  it('ignores a repeated id', () => {
    mockQuery({id: ['char1', 'char2']});
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(useCharacter).toHaveBeenCalledWith(undefined);
  });

  it('shows Loading... until the Character arrives', () => {
    jest.mocked(useCharacter).mockReturnValue(undefined);
    render(<CharacterPage />);

    expect(screen.getByRole('status')).toHaveTextContent('Loading...');
    expect(screen.queryByText(/Form for/)).not.toBeInTheDocument();
  });

  it("says so, with a way Home, when the Character doesn't exist or isn't the user's", () => {
    jest.mocked(useCharacter).mockReturnValue(null);
    render(<CharacterPage />);

    expect(screen.getByText('Character not found.')).toBeInTheDocument();
    expect(screen.getByRole('link', {name: 'Home'})).toHaveAttribute(
      'href',
      '/',
    );
    expect(screen.queryByText('Loading...')).not.toBeInTheDocument();
  });

  it('starts a fresh form for a different Character', () => {
    jest.mocked(useCharacter).mockReturnValue(character);
    const {rerender} = render(<CharacterPage />);

    jest
      .mocked(useCharacter)
      .mockReturnValue({...character, id: 'char2', name: 'Ash'});
    rerender(<CharacterPage />);
    expect(screen.getByText('Form for Ash')).toBeInTheDocument();
  });

  it('keeps the form when the same Character changes', () => {
    jest.mocked(useCharacter).mockReturnValue(character);
    const {rerender} = render(<CharacterPage />);

    jest.mocked(useCharacter).mockReturnValue({...character, name: 'Renamed'});
    rerender(<CharacterPage />);
    expect(screen.getByText('Form for Ember')).toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    jest.mocked(useCharacter).mockReturnValue(character);
    render(<CharacterPage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it.each([
    ['its name', character, 'Ember | Trackerheart'],
    ['loading', undefined, 'Character | Trackerheart'],
    ['not found', null, 'Character not found | Trackerheart'],
  ])('titles the page when %s', (_, value, title) => {
    jest.mocked(useCharacter).mockReturnValue(value);
    render(<CharacterPage />);

    expect(document.title).toBe(title);
  });

  it.each([
    ['its name', character, 'Ember'],
    ['loading', undefined, 'Character'],
    ['not found', null, 'Character'],
  ])('names the screen in a heading when %s', (_, value, heading) => {
    jest.mocked(useCharacter).mockReturnValue(value);
    render(<CharacterPage />);

    expect(
      screen.getByRole('heading', {level: 2, name: heading}),
    ).toBeInTheDocument();
  });
});
