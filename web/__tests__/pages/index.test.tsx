import {render, screen} from '@testing-library/react';
import HomePage from '../../src/pages/index';

// Stands in for the lists, which have their own tests.
jest.mock('../../src/components/Tracker', () => ({
  __esModule: true,
  default: () => <p>Games and Characters</p>,
}));

describe('Home page', () => {
  it('shows the app title and subtitle', () => {
    render(<HomePage />);

    expect(screen.getByRole('heading', {level: 1})).toHaveTextContent(
      'Trackerheart',
    );
    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'An app to track GM & Player resources in Daggerheart',
    );
  });

  it("shows the user's Games and Characters", () => {
    render(<HomePage />);

    expect(screen.getByText('Games and Characters')).toBeInTheDocument();
  });

  it('has no Back button', () => {
    render(<HomePage />);

    expect(screen.queryByRole('link', {name: 'Back'})).not.toBeInTheDocument();
  });

  it('ends with License & Credits', () => {
    render(<HomePage />);

    expect(screen.getAllByRole('link').at(-1)).toHaveTextContent(
      'License & Credits',
    );
  });
});
