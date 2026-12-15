import {render, screen, waitFor} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {signInWithApple, signInWithGoogle} from '../utils/auth';
import SignIn from './SignIn';

jest.mock('../utils/auth', () => ({
  signInWithApple: jest.fn(),
  signInWithGoogle: jest.fn(),
}));

describe('SignIn', () => {
  it('asks the user to sign in', () => {
    render(<SignIn />);

    expect(
      screen.getByText('Sign in to track your Games and Characters.'),
    ).toBeInTheDocument();
  });

  it('offers Apple, then Google', () => {
    render(<SignIn />);

    expect(
      screen.getAllByRole('button').map((button) => button.textContent),
    ).toEqual(['Sign in with Apple', 'Sign in with Google']);
  });

  it('gives both buttons the same size', () => {
    render(<SignIn />);

    const [apple, google] = screen.getAllByRole('button');
    for (const size of ['h-10', 'w-full']) {
      expect(apple).toHaveClass(size);
      expect(google).toHaveClass(size);
    }
  });

  it('links to the Privacy Policy', () => {
    render(<SignIn />);

    expect(screen.getByRole('link', {name: 'Privacy Policy'})).toHaveAttribute(
      'href',
      '/privacy',
    );
  });

  it.each([
    ['Apple', signInWithApple],
    ['Google', signInWithGoogle],
  ])('signs in with %s', async (provider, signInWith) => {
    jest.mocked(signInWith).mockResolvedValue({status: 'success'});
    render(<SignIn />);

    await userEvent.click(
      screen.getByRole('button', {name: `Sign in with ${provider}`}),
    );

    expect(signInWith).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('alert')).toBeEmptyDOMElement();
  });

  it('shows the error message when signing in fails', async () => {
    const message = 'Unable to sign in, please try again.';
    jest.mocked(signInWithGoogle).mockResolvedValue({status: 'error', message});
    render(<SignIn />);

    await userEvent.click(
      screen.getByRole('button', {name: 'Sign in with Google'}),
    );

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent(message),
    );
    expect(screen.getByTestId('flowbite-toast')).toHaveTextContent(message);
  });

  it('shows the conflict message naming the other provider', async () => {
    const message =
      'This email is already used with Google. Sign in with Google, then link Apple from your Account.';
    jest.mocked(signInWithApple).mockResolvedValue({status: 'error', message});
    render(<SignIn />);

    await userEvent.click(
      screen.getByRole('button', {name: 'Sign in with Apple'}),
    );

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent(message),
    );
  });

  it('shows nothing when the user cancels', async () => {
    jest.mocked(signInWithApple).mockResolvedValue({status: 'cancelled'});
    render(<SignIn />);

    await userEvent.click(
      screen.getByRole('button', {name: 'Sign in with Apple'}),
    );

    expect(signInWithApple).toHaveBeenCalled();
    expect(screen.getByRole('alert')).toBeEmptyDOMElement();
    expect(screen.queryByTestId('flowbite-toast')).not.toBeInTheDocument();
  });

  it('clears an earlier error when trying again', async () => {
    jest
      .mocked(signInWithGoogle)
      .mockResolvedValueOnce({status: 'error', message: 'Failed.'})
      .mockResolvedValueOnce({status: 'cancelled'});
    render(<SignIn />);
    const google = screen.getByRole('button', {name: 'Sign in with Google'});

    await userEvent.click(google);
    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent('Failed.'),
    );

    await userEvent.click(google);
    await waitFor(() =>
      expect(screen.getByRole('alert')).toBeEmptyDOMElement(),
    );
  });
});
