import SignIn from './SignIn';
import useAuth from '../hooks/useAuth';

interface Props {
  // the page's content, rendered only once signed in
  children: React.ReactNode;
}

// Gates a page's content on the sign-in state. While it's unknown this shows
// nothing, rather than the sign-in panel, so a signed-in user never sees it
// flash. Signed out, the sign-in panel takes the content's place, and the page
// stays where it is once the user signs in.
export default function RequireSignIn({children}: Props) {
  const auth = useAuth();

  if (auth.status === 'unknown') return null;
  if (auth.status === 'signedOut') return <SignIn />;
  return <>{children}</>;
}
