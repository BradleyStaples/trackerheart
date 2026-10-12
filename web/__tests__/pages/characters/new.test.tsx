import {render, screen} from '@testing-library/react';
import NewCharacterPage from '../../../src/pages/characters/new';
import type {Character} from '../../../src/utils/types';

// Stands in for the form, which has its own tests.
jest.mock('../../../src/components/Character', () => ({
  __esModule: true,
  default: ({character}: {character: Character | undefined}) => (
    <p>{character ? 'Existing Character form' : 'New Character form'}</p>
  ),
}));

describe('New Character page', () => {
  it('shows an empty Character form', () => {
    render(<NewCharacterPage />);

    expect(screen.getByText('New Character form')).toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    render(<NewCharacterPage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it('names the screen in a heading', () => {
    render(<NewCharacterPage />);

    expect(
      screen.getByRole('heading', {level: 2, name: 'New Character'}),
    ).toBeInTheDocument();
  });
});
