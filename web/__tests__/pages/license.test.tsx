import {render, screen} from '@testing-library/react';
import LicensePage from '../../src/pages/license';

describe('License & Credits page', () => {
  beforeEach(() => {
    render(<LicensePage />);
  });

  it('is titled License & Credits', () => {
    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'License & Credits',
    );
  });

  it('has Back, but no link to itself', () => {
    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.queryByRole('link', {name: 'License & Credits'}),
    ).not.toBeInTheDocument();
  });

  it('shows the Daggerheart Compatible image and potion logo', () => {
    expect(
      screen.getByRole('img', {name: 'Daggerheart Compatible'}),
    ).toHaveAttribute(
      'src',
      expect.stringContaining('daggerheart-compatible-logo.webp'),
    );
    expect(
      screen.getByRole('img', {name: 'Daggerheart potion logo'}),
    ).toHaveAttribute(
      'src',
      expect.stringContaining('daggerheart-logo-small.png'),
    );
  });

  it('credits the Daggerheart SRD under the Community Gaming License', () => {
    expect(
      screen.getByText(
        /This product includes material from the Daggerheart System Reference Document 1\.0, © Critical Role, LLC, under the terms of the/,
      ),
    ).toBeInTheDocument();

    const license = screen.getByRole('link', {
      name: 'Darrington Press Community Gaming License (opens in a new tab)',
    });
    expect(license).toHaveAttribute(
      'href',
      'https://darringtonpress.com/license',
    );
    expect(license).toHaveAttribute('target', '_blank');
  });

  it('links to more information', () => {
    expect(
      screen.getByText(/More information available at:/),
    ).toBeInTheDocument();

    const site = screen.getByRole('link', {
      name: 'https://www.daggerheart.com (opens in a new tab)',
    });
    expect(site).toHaveAttribute('href', 'https://www.daggerheart.com');
    expect(site).toHaveAttribute('target', '_blank');
  });

  it('shows the MIT License for the rest of the software', () => {
    expect(screen.getByText('MIT License')).toBeInTheDocument();
    expect(
      screen.getByText('Copyright © 2026 Bradley Staples'),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/^Permission is hereby granted, free of charge/),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/^THE SOFTWARE IS PROVIDED "AS IS"/),
    ).toBeInTheDocument();
  });
});
