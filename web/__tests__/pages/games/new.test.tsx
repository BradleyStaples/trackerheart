import {render, screen} from '@testing-library/react';
import NewGamePage from '../../../src/pages/games/new';
import type {Game} from '../../../src/utils/types';

// Stands in for the form, which has its own tests.
jest.mock('../../../src/components/Game', () => ({
  __esModule: true,
  default: ({game}: {game: Game | undefined}) => (
    <p>{game ? 'Existing Game form' : 'New Game form'}</p>
  ),
}));

describe('New Game page', () => {
  it('shows an empty Game form', () => {
    render(<NewGamePage />);

    expect(screen.getByText('New Game form')).toBeInTheDocument();
  });

  it('has Back and License & Credits', () => {
    render(<NewGamePage />);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toBeInTheDocument();
  });

  it('names the screen in a heading', () => {
    render(<NewGamePage />);

    expect(
      screen.getByRole('heading', {level: 2, name: 'New Game'}),
    ).toBeInTheDocument();
  });
});
