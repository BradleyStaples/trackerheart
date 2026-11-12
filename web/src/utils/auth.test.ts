import {
  getAuth,
  onAuthStateChanged,
  signInWithPopup,
  linkWithPopup,
  signOut as firebaseSignOut,
  GoogleAuthProvider,
  OAuthProvider,
  type User,
} from 'firebase/auth';
import {
  subscribeToAuth,
  signInWithApple,
  signInWithGoogle,
  linkProvider,
  signOut,
  ensureSignedIn,
  NotSignedInError,
  SIGN_IN_ERROR_MESSAGE,
  type AuthState,
} from './auth';

jest.mock('./firebase', () => ({getFirebaseApp: () => ({})}));

jest.mock('firebase/auth', () => ({
  getAuth: jest.fn(),
  onAuthStateChanged: jest.fn(),
  signInWithPopup: jest.fn(),
  linkWithPopup: jest.fn(),
  signOut: jest.fn(),
  GoogleAuthProvider: jest.fn(function (this: Record<string, unknown>) {
    this.providerId = 'google.com';
    this.setCustomParameters = jest.fn();
  }),
  OAuthProvider: jest.fn(function (
    this: Record<string, unknown>,
    providerId: string,
  ) {
    this.providerId = providerId;
    this.addScope = jest.fn();
  }),
}));

interface FakeAuth {
  currentUser: User | null;
  authStateReady: jest.Mock;
}

let auth: FakeAuth;

function makeUser(providerIds: string[], overrides: Partial<User> = {}): User {
  return {
    uid: 'uid-1',
    isAnonymous: false,
    email: 'rowan@example.com',
    providerData: providerIds.map((providerId) => ({
      providerId,
      email: 'rowan@example.com',
    })),
    ...overrides,
  } as unknown as User;
}

const anonymousUser = makeUser([], {isAnonymous: true, email: null});

function authError(code: string) {
  return Object.assign(new Error(code), {code});
}

beforeEach(() => {
  auth = {
    currentUser: null,
    authStateReady: jest.fn().mockResolvedValue(undefined),
  };
  jest.mocked(getAuth).mockReturnValue(auth as never);
  jest.spyOn(console, 'error').mockImplementation(() => {});
});

afterEach(() => {
  jest.mocked(console.error).mockRestore();
});

describe('subscribeToAuth', () => {
  let report: (user: User | null) => void;
  const unsubscribe = jest.fn();

  beforeEach(() => {
    jest.mocked(onAuthStateChanged).mockImplementation((_auth, next) => {
      report = next as (user: User | null) => void;
      return unsubscribe;
    });
  });

  it('reports signed out when there is no user', () => {
    const onChange = jest.fn();
    subscribeToAuth(onChange);
    report(null);
    expect(onChange).toHaveBeenCalledWith({status: 'signedOut'});
  });

  it('treats an anonymous user as signed out', () => {
    const onChange = jest.fn();
    subscribeToAuth(onChange);
    report(anonymousUser);
    expect(onChange).toHaveBeenCalledWith({status: 'signedOut'});
  });

  it('reports the uid, linked providers Apple first, and email', () => {
    const onChange = jest.fn();
    subscribeToAuth(onChange);
    report(makeUser(['google.com', 'apple.com']));
    expect(onChange).toHaveBeenCalledWith({
      status: 'signedIn',
      uid: 'uid-1',
      providers: ['apple', 'google'],
      email: 'rowan@example.com',
    } satisfies AuthState);
  });

  it("falls back to a provider's email when the user has none", () => {
    const onChange = jest.fn();
    subscribeToAuth(onChange);
    report(makeUser(['apple.com'], {email: null}));
    expect(onChange).toHaveBeenCalledWith(
      expect.objectContaining({email: 'rowan@example.com'}),
    );
  });

  it('ignores providers other than Apple and Google', () => {
    const onChange = jest.fn();
    subscribeToAuth(onChange);
    report(makeUser(['password', 'google.com']));
    expect(onChange).toHaveBeenCalledWith(
      expect.objectContaining({providers: ['google']}),
    );
  });

  it('stops listening when unsubscribed', () => {
    const stop = subscribeToAuth(jest.fn());
    stop();
    expect(unsubscribe).toHaveBeenCalled();
  });

  it('reports the new providers after a link', async () => {
    const user = makeUser(['google.com']);
    auth.currentUser = user;
    jest.mocked(linkWithPopup).mockImplementation(async () => {
      (user as unknown as {providerData: unknown[]}).providerData.push({
        providerId: 'apple.com',
        email: 'rowan@example.com',
      });
      return {user} as never;
    });
    const onChange = jest.fn();
    subscribeToAuth(onChange);

    await linkProvider('apple');

    expect(onChange).toHaveBeenLastCalledWith(
      expect.objectContaining({providers: ['apple', 'google']}),
    );
  });

  it("doesn't report links after unsubscribing", async () => {
    auth.currentUser = makeUser(['google.com']);
    jest.mocked(linkWithPopup).mockResolvedValue({} as never);
    const onChange = jest.fn();
    subscribeToAuth(onChange)();

    await linkProvider('apple');

    expect(onChange).not.toHaveBeenCalled();
  });
});

describe.each([
  ['signInWithApple', signInWithApple, 'apple.com', 'Google', 'Apple'],
  ['signInWithGoogle', signInWithGoogle, 'google.com', 'Apple', 'Google'],
])('%s', (_name, signIn, providerId, other, self) => {
  it('signs in with a popup for the provider', async () => {
    jest.mocked(signInWithPopup).mockResolvedValue({} as never);
    await expect(signIn()).resolves.toEqual({status: 'success'});
    expect(signInWithPopup).toHaveBeenCalledWith(
      auth,
      expect.objectContaining({providerId}),
    );
  });

  it('signs in fresh rather than linking to an anonymous user', async () => {
    auth.currentUser = anonymousUser;
    jest.mocked(signInWithPopup).mockResolvedValue({} as never);
    await signIn();
    expect(signInWithPopup).toHaveBeenCalled();
    expect(linkWithPopup).not.toHaveBeenCalled();
  });

  it.each(['auth/popup-closed-by-user', 'auth/cancelled-popup-request'])(
    'treats %s as a silent cancel',
    async (code) => {
      jest.mocked(signInWithPopup).mockRejectedValue(authError(code));
      await expect(signIn()).resolves.toEqual({status: 'cancelled'});
    },
  );

  it('names the other provider when the email is already used', async () => {
    jest
      .mocked(signInWithPopup)
      .mockRejectedValue(
        authError('auth/account-exists-with-different-credential'),
      );
    await expect(signIn()).resolves.toEqual({
      status: 'error',
      message: `This email is already used with ${other}. Sign in with ${other}, then link ${self} from your Account.`,
    });
  });

  it('reports any other failure', async () => {
    jest
      .mocked(signInWithPopup)
      .mockRejectedValue(authError('auth/network-request-failed'));
    await expect(signIn()).resolves.toEqual({
      status: 'error',
      message: SIGN_IN_ERROR_MESSAGE,
    });
  });
});

describe('provider setup', () => {
  it('asks Google to let the user pick an account', async () => {
    jest.mocked(signInWithPopup).mockResolvedValue({} as never);
    await signInWithGoogle();
    const google = jest.mocked(GoogleAuthProvider).mock.instances[0];
    expect(google.setCustomParameters).toHaveBeenCalledWith({
      prompt: 'select_account',
    });
  });

  it("asks Apple for the user's email", async () => {
    jest.mocked(signInWithPopup).mockResolvedValue({} as never);
    await signInWithApple();
    expect(OAuthProvider).toHaveBeenCalledWith('apple.com');
    const apple = jest.mocked(OAuthProvider).mock.instances[0];
    expect(apple.addScope).toHaveBeenCalledWith('email');
  });
});

describe('linkProvider', () => {
  it('links the provider to the signed-in user with a popup', async () => {
    const user = makeUser(['google.com']);
    auth.currentUser = user;
    jest.mocked(linkWithPopup).mockResolvedValue({user} as never);

    await expect(linkProvider('apple')).resolves.toEqual({status: 'success'});
    expect(linkWithPopup).toHaveBeenCalledWith(
      user,
      expect.objectContaining({providerId: 'apple.com'}),
    );
  });

  it('never links to an anonymous user', async () => {
    auth.currentUser = anonymousUser;
    await expect(linkProvider('google')).resolves.toEqual({
      status: 'error',
      message: SIGN_IN_ERROR_MESSAGE,
    });
    expect(linkWithPopup).not.toHaveBeenCalled();
  });

  it('fails while signed out', async () => {
    await expect(linkProvider('google')).resolves.toEqual({
      status: 'error',
      message: SIGN_IN_ERROR_MESSAGE,
    });
    expect(linkWithPopup).not.toHaveBeenCalled();
  });

  it.each(['auth/popup-closed-by-user', 'auth/cancelled-popup-request'])(
    'treats %s as a silent cancel',
    async (code) => {
      auth.currentUser = makeUser(['google.com']);
      jest.mocked(linkWithPopup).mockRejectedValue(authError(code));
      await expect(linkProvider('apple')).resolves.toEqual({
        status: 'cancelled',
      });
    },
  );

  it.each(['auth/credential-already-in-use', 'auth/email-already-in-use'])(
    'explains %s as the provider having its own account',
    async (code) => {
      auth.currentUser = makeUser(['google.com']);
      jest.mocked(linkWithPopup).mockRejectedValue(authError(code));
      await expect(linkProvider('apple')).resolves.toEqual({
        status: 'error',
        message:
          'That Apple account already has its own Trackerheart account. To link it here, sign in with Apple and delete that account first.',
      });
    },
  );

  it('reports any other failure', async () => {
    auth.currentUser = makeUser(['apple.com']);
    jest
      .mocked(linkWithPopup)
      .mockRejectedValue(authError('auth/internal-error'));
    await expect(linkProvider('google')).resolves.toEqual({
      status: 'error',
      message: SIGN_IN_ERROR_MESSAGE,
    });
  });
});

describe('signOut', () => {
  it('signs out of Firebase', async () => {
    jest.mocked(firebaseSignOut).mockResolvedValue();
    await signOut();
    expect(firebaseSignOut).toHaveBeenCalledWith(auth);
  });
});

describe('ensureSignedIn', () => {
  it('waits for the auth state, then resolves to the uid', async () => {
    auth.authStateReady.mockImplementation(async () => {
      auth.currentUser = makeUser(['google.com']);
    });
    await expect(ensureSignedIn()).resolves.toBe('uid-1');
  });

  it('rejects with NotSignedInError when signed out', async () => {
    await expect(ensureSignedIn()).rejects.toBeInstanceOf(NotSignedInError);
  });

  it('rejects with NotSignedInError for an anonymous user', async () => {
    auth.currentUser = anonymousUser;
    await expect(ensureSignedIn()).rejects.toBeInstanceOf(NotSignedInError);
  });

  it('never signs in', async () => {
    await ensureSignedIn().catch(() => {});
    expect(signInWithPopup).not.toHaveBeenCalled();
  });

  it('checks again on each call, so a later sign-in is seen', async () => {
    await expect(ensureSignedIn()).rejects.toBeInstanceOf(NotSignedInError);
    auth.currentUser = makeUser(['apple.com']);
    await expect(ensureSignedIn()).resolves.toBe('uid-1');
  });
});
