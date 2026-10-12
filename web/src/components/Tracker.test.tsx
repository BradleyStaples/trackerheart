import {render, screen} from '@testing-library/react';
import useDataStore from '../hooks/useDataStore';
import Tracker from './Tracker';

jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));

describe('Tracker', () => {
  it("shows the user's Games, then their Characters", async () => {
    jest
      .mocked(useDataStore)
      .mockReturnValue({
        getGames: jest.fn().mockResolvedValue([]),
        getCharacters: jest.fn().mockResolvedValue([]),
      } as unknown as ReturnType<typeof useDataStore>);
    render(<Tracker />);

    const headings = await screen.findAllByRole('heading');
    expect(headings.map((heading) => heading.textContent)).toEqual([
      'As GM, Your Games:',
      'As a Player, Your Characters:',
    ]);
    expect(screen.getAllByRole('link').map((link) => link.textContent)).toEqual(
      ['Add New Game', 'Add New Character'],
    );
  });
});
