import {useEffect, useState} from 'react';
import Link from 'next/link';
import {useRouter} from 'next/router';
import Button from '../components/Button';
import ConfirmDialog from '../components/ConfirmDialog';
import Toast from '../components/Toast';
import Wrapper from '../components/Wrapper';
import useAuth from '../hooks/useAuth';
import useDataStore from '../hooks/useDataStore';
import {
  AUTH_PROVIDERS,
  PROVIDER_LABELS,
  deleteAccount,
  linkProvider,
  signOut,
  type AuthProviderName,
} from '../utils/auth';

interface Message {
  text: string;
  tone: 'success' | 'error';
}

// "Signed in with Apple and Google as rowan@example.com", Apple first
function signedInText(providers: AuthProviderName[], email: string | null) {
  const names = providers.map((provider) => PROVIDER_LABELS[provider]);
  const via = names.length ? ` with ${names.join(' and ')}` : '';
  return `Signed in${via}${email ? ` as ${email}` : ''}`;
}

// How the user is signed in, linking the other provider, signing out and
// deleting the account (see Account in docs/requirements.md). Google Play
// links here for account deletion, so it works when opened by URL.
export default function AccountPage() {
  const auth = useAuth();
  const router = useRouter();
  const {deleteAccountData} = useDataStore();
  const [busy, setBusy] = useState<'linking' | 'deleting'>();
  const [confirmingDelete, setConfirmingDelete] = useState(false);
  const [message, setMessage] = useState<Message>();

  // Waits while the sign-in state is unknown, so reloading the page while
  // signed in stays here. Signing out or deleting the account lands here too.
  // replace, so Back from Home doesn't return to this page.
  useEffect(() => {
    if (auth.status === 'signedOut') router.replace('/');
  }, [auth.status, router]);

  const unlinked =
    auth.status === 'signedIn'
      ? AUTH_PROVIDERS.find((provider) => !auth.providers.includes(provider))
      : undefined;

  const linked =
    auth.status === 'signedIn'
      ? AUTH_PROVIDERS.find((provider) => auth.providers.includes(provider))
      : undefined;

  const handleLink = async (provider: AuthProviderName) => {
    setMessage(undefined);
    setBusy('linking');
    const result = await linkProvider(provider);
    setBusy(undefined);
    if (result.status === 'success') {
      setMessage({
        text: `${PROVIDER_LABELS[provider]} linked.`,
        tone: 'success',
      });
    } else if (result.status === 'error') {
      setMessage({text: result.message, tone: 'error'});
    }
  };

  const handleSignOut = async () => {
    try {
      await signOut();
    } catch (error) {
      console.error('Unable to sign out', {error});
    }
  };

  // Once the Auth user is deleted, the sign-in state turns signed out and the
  // effect above goes Home, so success has nothing more to do.
  const handleDelete = async () => {
    setConfirmingDelete(false);
    setMessage(undefined);
    setBusy('deleting');
    const result = await deleteAccount(deleteAccountData);
    if (result.status !== 'success') setBusy(undefined);
    if (result.status === 'error') {
      setMessage({text: result.message, tone: 'error'});
    }
  };

  return (
    <Wrapper title='Account' subtitle='Account'>
      {auth.status === 'signedIn' && (
        <div className='flex flex-col gap-4'>
          <p className='text-center wrap-break-word'>
            {signedInText(auth.providers, auth.email)}
          </p>
          {unlinked && linked && (
            <Button
              label={`Link ${PROVIDER_LABELS[unlinked]} to ${PROVIDER_LABELS[linked]} account`}
              variant='tertiary'
              size='full'
              disabled={!!busy}
              onClick={() => handleLink(unlinked)}
            />
          )}
          <Button
            label='Sign Out'
            variant='tertiary'
            size='full'
            disabled={busy === 'deleting'}
            onClick={handleSignOut}
          />
          <Button
            label={busy === 'deleting' ? 'Deleting...' : 'Delete Account'}
            variant='destructive'
            size='full'
            disabled={!!busy}
            onClick={() => setConfirmingDelete(true)}
          />
          <p className='text-center'>
            <Link
              href='/privacy'
              className='text-dh-teal-light hover:text-dh-gold-light text-sm underline'
            >
              Privacy Policy
            </Link>
          </p>
          <ConfirmDialog
            show={confirmingDelete}
            title='Delete Account'
            message='Delete your account and all your Games and Characters? This cannot be undone.'
            confirmLabel='Delete'
            onConfirm={handleDelete}
            onCancel={() => setConfirmingDelete(false)}
          />
        </div>
      )}
      <Toast
        message={message?.text ?? ''}
        show={!!message}
        tone={message?.tone}
        onHide={() => setMessage(undefined)}
      />
    </Wrapper>
  );
}
