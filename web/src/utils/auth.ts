import {
  getAuth,
  onAuthStateChanged,
  signInWithPopup,
  linkWithPopup,
  reauthenticateWithPopup,
  revokeAccessToken,
  deleteUser,
  signOut as firebaseSignOut,
  GoogleAuthProvider,
  OAuthProvider,
  type AuthProvider as FirebaseAuthProvider,
  type User,
  type Unsubscribe,
} from 'firebase/auth';
import {getFirebaseApp} from './firebase';

// Sign-in with Apple and Google through Firebase Authentication (see Sign-in
// in docs/requirements.md). Popups rather than redirects, because redirects
// break in browsers that block third-party storage unless the authDomain is
// the site's own domain.

export type AuthProviderName = 'apple' | 'google';

// Apple first, wherever providers are listed or offered.
export const AUTH_PROVIDERS: readonly AuthProviderName[] = ['apple', 'google'];

export const PROVIDER_LABELS: Record<AuthProviderName, string> = {
  apple: 'Apple',
  google: 'Google',
};

const PROVIDER_IDS: Record<AuthProviderName, string> = {
  apple: 'apple.com',
  google: 'google.com',
};

// The unknown state, before Firebase has restored a saved session, is left to
// callers: subscribeToAuth only reports once it's known.
export type AuthState =
  | {status: 'signedOut'}
  | {
      status: 'signedIn';
      uid: string;
      // linked providers, Apple first
      providers: AuthProviderName[];
      email: string | null;
    };

// What a sign-in or link attempt came to. A cancel shows nothing, so it
// carries no message; an error carries the message to show.
export type AuthResult =
  | {status: 'success'}
  | {status: 'cancelled'}
  | {status: 'error'; message: string};

export const SIGN_IN_ERROR_MESSAGE = 'Unable to sign in, please try again.';
export const DELETE_ERROR_MESSAGE = 'Error deleting, please try again.';

export class NotSignedInError extends Error {
  constructor() {
    super('Not signed in.');
    this.name = 'NotSignedInError';
  }
}

function getFirebaseAuth() {
  return getAuth(getFirebaseApp());
}

function otherProvider(provider: AuthProviderName): AuthProviderName {
  return provider === 'apple' ? 'google' : 'apple';
}

// D3: Firebase allows one account per email address, so signing in with one
// provider finds the email already used with the other. There are only two
// providers, so the other one is always the one the email uses.
export function emailInUseMessage(provider: AuthProviderName): string {
  const other = PROVIDER_LABELS[otherProvider(provider)];
  return `This email is already used with ${other}. Sign in with ${other}, then link ${PROVIDER_LABELS[provider]} from your Account.`;
}

// The provider being linked already signed in by itself, so it has its own
// Firebase user. The apps never merge accounts.
export function accountInUseMessage(provider: AuthProviderName): string {
  const label = PROVIDER_LABELS[provider];
  return `That ${label} account already has its own Trackerheart account. To link it here, sign in with ${label} and delete that account first.`;
}

function createProvider(provider: AuthProviderName): FirebaseAuthProvider {
  if (provider === 'google') {
    const google = new GoogleAuthProvider();
    // so after signing out, the user can pick a different Google account
    google.setCustomParameters({prompt: 'select_account'});
    return google;
  }
  const apple = new OAuthProvider(PROVIDER_IDS.apple);
  apple.addScope('email');
  return apple;
}

// Checks the code rather than instanceof FirebaseError, so tests can reject
// with plain errors.
function errorCode(error: unknown): string | undefined {
  if (typeof error === 'object' && error !== null && 'code' in error) {
    const {code} = error as {code: unknown};
    return typeof code === 'string' ? code : undefined;
  }
  return undefined;
}

const CANCEL_CODES = new Set([
  'auth/popup-closed-by-user',
  'auth/cancelled-popup-request',
]);

// An anonymous session from an earlier version of the app counts as signed
// out (D2).
function isSignedIn(user: User | null): user is User {
  return user !== null && !user.isAnonymous;
}

function toAuthState(user: User | null): AuthState {
  if (!isSignedIn(user)) return {status: 'signedOut'};
  const linked = new Set(user.providerData.map((info) => info.providerId));
  const providers = AUTH_PROVIDERS.filter((provider) =>
    linked.has(PROVIDER_IDS[provider]),
  );
  const email =
    user.email ?? user.providerData.find((info) => info.email)?.email ?? null;
  return {status: 'signedIn', uid: user.uid, providers, email};
}

// onAuthStateChanged doesn't fire when a provider is linked, since the user
// stays the same, so linkProvider reports the new providers through these.
const linkListeners = new Set<() => void>();

// Calls back once the sign-in state is known and on every change after that.
export function subscribeToAuth(
  onChange: (state: AuthState) => void,
): Unsubscribe {
  const auth = getFirebaseAuth();
  const unsubscribe = onAuthStateChanged(auth, (user) =>
    onChange(toAuthState(user)),
  );
  const onLink = () => onChange(toAuthState(auth.currentUser));
  linkListeners.add(onLink);
  return () => {
    linkListeners.delete(onLink);
    unsubscribe();
  };
}

// Always signs in fresh. Any anonymous session is replaced rather than linked,
// so nothing made anonymously carries over (D2).
async function signInWith(provider: AuthProviderName): Promise<AuthResult> {
  try {
    await signInWithPopup(getFirebaseAuth(), createProvider(provider));
    return {status: 'success'};
  } catch (error) {
    const code = errorCode(error);
    if (code && CANCEL_CODES.has(code)) return {status: 'cancelled'};
    console.error(`Error signing in with ${PROVIDER_LABELS[provider]}:`, error);
    if (code === 'auth/account-exists-with-different-credential') {
      return {status: 'error', message: emailInUseMessage(provider)};
    }
    return {status: 'error', message: SIGN_IN_ERROR_MESSAGE};
  }
}

export function signInWithApple(): Promise<AuthResult> {
  return signInWith('apple');
}

export function signInWithGoogle(): Promise<AuthResult> {
  return signInWith('google');
}

// Links a provider not yet linked to the signed-in user, so they can sign in
// either way (D3). Never links to an anonymous user (D2).
export async function linkProvider(
  provider: AuthProviderName,
): Promise<AuthResult> {
  const user = getFirebaseAuth().currentUser;
  if (!isSignedIn(user)) {
    console.error('Cannot link a provider while signed out.');
    return {status: 'error', message: SIGN_IN_ERROR_MESSAGE};
  }
  try {
    await linkWithPopup(user, createProvider(provider));
    linkListeners.forEach((listener) => listener());
    return {status: 'success'};
  } catch (error) {
    const code = errorCode(error);
    if (code && CANCEL_CODES.has(code)) return {status: 'cancelled'};
    console.error(`Error linking ${PROVIDER_LABELS[provider]}:`, error);
    if (
      code === 'auth/credential-already-in-use' ||
      code === 'auth/email-already-in-use'
    ) {
      return {status: 'error', message: accountInUseMessage(provider)};
    }
    return {status: 'error', message: SIGN_IN_ERROR_MESSAGE};
  }
}

export function signOut(): Promise<void> {
  return firebaseSignOut(getFirebaseAuth());
}

// Deletes the signed-in user's account (D5), following "Deleting an account"
// in docs/data-model.md:
//
// 1. Sign in again, since deleting the Auth user needs a recent sign-in. Apple
//    when it's linked, because its sign-in also returns the access token step
//    3 revokes; otherwise Google. Cancelling stops here and shows nothing.
// 2. deleteData deletes every Game and Character the user owns. It's passed in
//    so this module doesn't depend on Firestore.
// 3. If Apple is linked, revoke the Apple token. revokeAccessToken needs a
//    current user, so this comes before step 4.
// 4. Delete the Firebase Auth user, which signs out.
//
// Any failure reports DELETE_ERROR_MESSAGE. A retry redoes every step, so it
// finishes a delete that stopped partway.
export async function deleteAccount(
  deleteData: () => Promise<void>,
): Promise<AuthResult> {
  const auth = getFirebaseAuth();
  const user = auth.currentUser;
  if (!isSignedIn(user)) {
    console.error('Cannot delete an account while signed out.');
    return {status: 'error', message: DELETE_ERROR_MESSAGE};
  }
  const state = toAuthState(user);
  const providers = state.status === 'signedIn' ? state.providers : [];
  const provider: AuthProviderName = providers.includes('apple')
    ? 'apple'
    : 'google';

  try {
    const result = await reauthenticateWithPopup(
      user,
      createProvider(provider),
    );
    await deleteData();
    if (provider === 'apple') {
      const token = OAuthProvider.credentialFromResult(result)?.accessToken;
      if (!token) throw new Error('Apple returned no access token to revoke.');
      await revokeAccessToken(auth, token);
    }
    await deleteUser(user);
    return {status: 'success'};
  } catch (error) {
    const code = errorCode(error);
    if (code && CANCEL_CODES.has(code)) return {status: 'cancelled'};
    console.error('Error deleting account:', error);
    return {status: 'error', message: DELETE_ERROR_MESSAGE};
  }
}

// Security rules identify users by their Firebase Auth uid, so every read and
// write waits for this first. It never signs in: it waits for Firebase to
// restore any saved session, then resolves to the signed-in user's uid or
// rejects with NotSignedInError.
export async function ensureSignedIn(): Promise<string> {
  const auth = getFirebaseAuth();
  await auth.authStateReady();
  const user = auth.currentUser;
  if (!isSignedIn(user)) throw new NotSignedInError();
  return user.uid;
}
