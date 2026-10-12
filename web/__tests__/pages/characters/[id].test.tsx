import {render, screen} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import {useState} from 'react';
import useCharacter from '../../../src/hooks/useCharacter';
import CharacterPage from '../../../src/pages/characters/[id]';
import type {Character} from '../../../src/utils/types';

jest.mock('next/router', () => ({useRouter: jest.fn()}));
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

    expect(screen.getByText('Loading...')).toBeInTheDocument();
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
});
