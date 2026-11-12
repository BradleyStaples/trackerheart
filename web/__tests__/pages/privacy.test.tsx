import {render, screen} from '@testing-library/react';
import PrivacyPage from '../../src/pages/privacy';

describe('Privacy Policy page', () => {
  beforeEach(() => {
    render(<PrivacyPage />);
  });

  it('is titled Privacy Policy', () => {
    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'Privacy Policy',
    );
  });

  it('has Back and the License & Credits and How To Play footer', () => {
    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toHaveAttribute('href', '/license');
    expect(screen.getByRole('link', {name: 'How To Play'})).toHaveAttribute(
      'href',
      '/how-to-play',
    );
  });

  it('shows when it was last updated', () => {
    expect(screen.getByText(/^Last updated: \w+ \d+, \d{4}$/)).toBeVisible();
  });

  it.each([
    'What we store',
    'Who can see it',
    "What we don't do",
    'Who processes it',
    'How long we keep it',
    'Deleting your account',
    'Children',
    'Changes to this policy',
    'Contact us',
  ])('has a %s section', (name) => {
    expect(screen.getByRole('heading', {level: 3, name})).toBeInTheDocument();
  });

  it('says there are no ads, analytics or sale of data', () => {
    expect(
      screen.getByText(/no ads and no analytics or tracking/),
    ).toBeInTheDocument();
    expect(screen.getByText(/sell your data/)).toBeInTheDocument();
  });

  it("links to Firebase's privacy page in a new tab", () => {
    const link = screen.getByRole('link', {
      name: 'Privacy and Security in Firebase (opens in a new tab)',
    });
    expect(link).toHaveAttribute(
      'href',
      'https://firebase.google.com/support/privacy',
    );
    expect(link).toHaveAttribute('target', '_blank');
  });

  it('links to the Account page for deleting the account', () => {
    expect(
      screen.getByRole('link', {name: 'trackerheart.com/account'}),
    ).toHaveAttribute('href', '/account');
  });

  it('links to the contact email', () => {
    const link = screen.getByRole('link', {name: /@/});
    expect(link.getAttribute('href')).toMatch(/^mailto:.+@.+/);
  });
});
