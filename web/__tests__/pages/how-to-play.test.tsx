import {render, screen} from '@testing-library/react';
import HowToPlayPage from '../../src/pages/how-to-play';

describe('How To Play page', () => {
  beforeEach(() => {
    render(<HowToPlayPage />);
  });

  it('is titled How To Play', () => {
    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'How To Play',
    );
  });

  it('has Back and License & Credits, but no link to itself', () => {
    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(screen.getAllByRole('link').at(-1)).toHaveTextContent(
      'License & Credits',
    );
    expect(
      screen.queryByRole('link', {name: 'How To Play'}),
    ).not.toBeInTheDocument();
  });

  it('starts with signing in, then walks through the GM and player steps', () => {
    expect(
      screen.getAllByRole('heading', {level: 3}).map((h) => h.textContent),
    ).toEqual(['Getting started', 'For the GM', 'For players', 'Good to know']);
    expect(
      screen.getAllByRole('heading', {level: 4}).map((h) => h.textContent),
    ).toEqual([
      '1. Sign in',
      '2. Find your way around',
      '1. Create a Game',
      '2. Share the Invite Code',
      '3. Set Fear and watch the table',
      '1. Create a Character',
      '2. Join the Game',
      '3. Play',
    ]);
  });

  it('shows a described screenshot for each step', () => {
    const screenshots = screen
      .getAllByRole('img')
      // next/image serves the file through its optimizer, as an encoded URL
      .filter((img) =>
        decodeURIComponent(img.getAttribute('src') ?? '').includes(
          '/how-to-play/',
        ),
      );

    expect(screenshots).toHaveLength(9);
    for (const screenshot of screenshots) {
      expect(screenshot.getAttribute('alt')).not.toBe('');
    }
  });

  it('links to Daggerheart in a new tab', () => {
    const link = screen.getByRole('link', {
      name: 'Daggerheart (opens in a new tab)',
    });
    expect(link).toHaveAttribute('href', 'https://www.daggerheart.com');
    expect(link).toHaveAttribute('target', '_blank');
  });
});
