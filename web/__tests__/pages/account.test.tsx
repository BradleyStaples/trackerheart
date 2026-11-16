import {act, render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import useAuth, {type AuthStatus} from '../../src/hooks/useAuth';
import AccountPage from '../../src/pages/account';
import {
  deleteAccount,
  linkProvider,
  signOut,
  type AuthProviderName,
} from '../../src/utils/auth';

const router = {replace: jest.fn(() => Promise.resolve(true))};
jest.mock('next/router', () => ({useRouter: () => router}));
jest.mock('../../src/hooks/useAuth', () => ({
  __esModule: true,
  default: jest.fn(),
}));
const deleteAccountData = jest.fn();
jest.mock('../../src/hooks/useDataStore', () => ({
  __esModule: true,
  default: () => ({deleteAccountData}),
}));
jest.mock('../../src/utils/auth', () => {
  // the real module loads Firebase, so its constants are copied here
  return {
    AUTH_PROVIDERS: ['apple', 'google'],
    PROVIDER_LABELS: {apple: 'Apple', google: 'Google'},
    linkProvider: jest.fn(),
    signOut: jest.fn(),
    deleteAccount: jest.fn(),
  };
});

const DELETE_MESSAGE =
  'Delete your account and all your Games and Characters? This cannot be undone.';

function signedInWith(
  providers: AuthProviderName[],
  email: string | null = 'rowan@example.com',
): AuthStatus {
  return {status: 'signedIn', uid: 'user1', providers, email};
}

async function openDeleteDialog() {
  await userEvent.click(screen.getByRole('button', {name: 'Delete Account'}));
  await screen.findByText(DELETE_MESSAGE);
}

describe('Account page', () => {
  beforeEach(() => {
    jest.mocked(useAuth).mockReturnValue(signedInWith(['google']));
    jest.mocked(signOut).mockResolvedValue();
  });

  describe('signed in with', () => {
    it.each([
      [['google'], 'Signed in with Google as rowan@example.com'],
      [['apple'], 'Signed in with Apple as rowan@example.com'],
      [
        ['apple', 'google'],
        'Signed in with Apple and Google as rowan@example.com',
      ],
    ] as [AuthProviderName[], string][])('%j', (providers, text) => {
      jest.mocked(useAuth).mockReturnValue(signedInWith(providers));
      render(<AccountPage />);

      expect(screen.getByText(text)).toBeVisible();
    });

    it('leaves out the email when there is none', () => {
      jest.mocked(useAuth).mockReturnValue(signedInWith(['apple'], null));
      render(<AccountPage />);

      expect(screen.getByText('Signed in with Apple')).toBeVisible();
    });
  });

  it('is titled Account, with Back and the footer', () => {
    render(<AccountPage />);

    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'Account',
    );
    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
    expect(
      screen.getByRole('link', {name: 'License & Credits'}),
    ).toHaveAttribute('href', '/license');
    expect(screen.getByRole('link', {name: 'How To Play'})).toHaveAttribute(
      'href',
      '/how-to-play',
    );
  });

  it('links to the Privacy Policy', () => {
    render(<AccountPage />);

    expect(screen.getByRole('link', {name: 'Privacy Policy'})).toHaveAttribute(
      'href',
      '/privacy',
    );
  });

  describe('linking', () => {
    it.each([
      [['google'], 'Link Apple to Google account'],
      [['apple'], 'Link Google to Apple account'],
    ] as [AuthProviderName[], string][])(
      'offers the provider not yet linked (%j)',
      (providers, label) => {
        jest.mocked(useAuth).mockReturnValue(signedInWith(providers));
        render(<AccountPage />);

        expect(screen.getByRole('button', {name: label})).toBeVisible();
      },
    );

    it('offers nothing once both are linked', () => {
      jest.mocked(useAuth).mockReturnValue(signedInWith(['apple', 'google']));
      render(<AccountPage />);

      expect(
        screen.queryByRole('button', {name: /^Link/}),
      ).not.toBeInTheDocument();
    });

    it('links the provider and confirms', async () => {
      jest.mocked(linkProvider).mockResolvedValue({status: 'success'});
      render(<AccountPage />);

      await userEvent.click(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      );

      expect(linkProvider).toHaveBeenCalledWith('apple');
      expect(await screen.findByRole('status')).toHaveTextContent(
        'Apple linked.',
      );
    });

    it('shows the error when linking fails', async () => {
      const message =
        'That Apple account already has its own Trackerheart account. To link it here, sign in with Apple and delete that account first.';
      jest.mocked(linkProvider).mockResolvedValue({status: 'error', message});
      render(<AccountPage />);

      await userEvent.click(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      );

      expect(await screen.findByRole('alert')).toHaveTextContent(message);
    });

    it('shows nothing when linking is cancelled', async () => {
      jest.mocked(linkProvider).mockResolvedValue({status: 'cancelled'});
      render(<AccountPage />);

      await userEvent.click(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      );

      expect(screen.queryByTestId('flowbite-toast')).not.toBeInTheDocument();
      expect(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      ).toBeEnabled();
    });
  });

  it('signs out without asking', async () => {
    render(<AccountPage />);

    await userEvent.click(screen.getByRole('button', {name: 'Sign Out'}));

    expect(signOut).toHaveBeenCalled();
    expect(screen.queryByText(DELETE_MESSAGE)).not.toBeInTheDocument();
  });

  describe('Delete Account', () => {
    it('asks first, and does nothing on Cancel', async () => {
      render(<AccountPage />);

      await openDeleteDialog();
      await userEvent.click(screen.getByRole('button', {name: 'Cancel'}));

      await waitFor(() =>
        expect(screen.queryByText(DELETE_MESSAGE)).not.toBeInTheDocument(),
      );
      expect(deleteAccount).not.toHaveBeenCalled();
    });

    it("deletes the account and the user's data once confirmed", async () => {
      jest.mocked(deleteAccount).mockResolvedValue({status: 'success'});
      render(<AccountPage />);

      await openDeleteDialog();
      await userEvent.click(screen.getByRole('button', {name: 'Delete'}));

      expect(deleteAccount).toHaveBeenCalledWith(deleteAccountData);
    });

    it('disables the buttons while deleting', async () => {
      jest.mocked(deleteAccount).mockReturnValue(new Promise(() => {}));
      render(<AccountPage />);

      await openDeleteDialog();
      await userEvent.click(screen.getByRole('button', {name: 'Delete'}));

      expect(screen.getByRole('button', {name: 'Deleting...'})).toBeDisabled();
      expect(
        screen.getByRole('button', {name: 'Link Apple to Google account'}),
      ).toBeDisabled();
      expect(screen.getByRole('button', {name: 'Sign Out'})).toBeDisabled();
    });

    it('stays on the page and shows the error when it fails', async () => {
      jest
        .mocked(deleteAccount)
        .mockResolvedValue({
          status: 'error',
          message: 'Error deleting, please try again.',
        });
      render(<AccountPage />);

      await openDeleteDialog();
      await userEvent.click(screen.getByRole('button', {name: 'Delete'}));

      expect(await screen.findByRole('alert')).toHaveTextContent(
        'Error deleting, please try again.',
      );
      expect(router.replace).not.toHaveBeenCalled();
      expect(
        screen.getByRole('button', {name: 'Delete Account'}),
      ).toBeEnabled();
    });

    it('shows nothing when the sign-in again is cancelled', async () => {
      jest.mocked(deleteAccount).mockResolvedValue({status: 'cancelled'});
      render(<AccountPage />);

      await openDeleteDialog();
      await userEvent.click(screen.getByRole('button', {name: 'Delete'}));

      expect(screen.queryByTestId('flowbite-toast')).not.toBeInTheDocument();
      expect(
        screen.getByRole('button', {name: 'Delete Account'}),
      ).toBeEnabled();
    });
  });

  describe('signed out', () => {
    it('goes Home, replacing this page', async () => {
      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      render(<AccountPage />);
      await act(async () => {});

      expect(router.replace).toHaveBeenCalledWith('/');
      expect(
        screen.queryByRole('button', {name: 'Sign Out'}),
      ).not.toBeInTheDocument();
    });

    it('goes Home after signing out or deleting the account', () => {
      const {rerender} = render(<AccountPage />);
      expect(router.replace).not.toHaveBeenCalled();

      jest.mocked(useAuth).mockReturnValue({status: 'signedOut'});
      rerender(<AccountPage />);

      expect(router.replace).toHaveBeenCalledWith('/');
    });

    it('waits while the sign-in state is unknown', () => {
      jest.mocked(useAuth).mockReturnValue({status: 'unknown'});
      render(<AccountPage />);

      expect(router.replace).not.toHaveBeenCalled();
      expect(
        screen.queryByRole('button', {name: 'Sign Out'}),
      ).not.toBeInTheDocument();
      expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
        'Account',
      );
    });
  });
});
