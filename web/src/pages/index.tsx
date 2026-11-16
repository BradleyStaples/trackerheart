import SignIn from '../components/SignIn';
import Tracker from '../components/Tracker';
import Wrapper from '../components/Wrapper';
import useAuth from '../hooks/useAuth';

export default function HomePage() {
  const auth = useAuth();

  // While the sign-in state is unknown, the space for the sign-in panel or
  // the lists stays empty, with a minimum height so the footer doesn't jump
  // when they appear. Keying the lists by uid refetches them when a different
  // user signs in. The footer links to Account only while signed in.
  return (
    <Wrapper
      subtitle='An app to track GM & Player resources in Daggerheart'
      back={false}
      accountLink={auth.status === 'signedIn'}
    >
      <div className='min-h-60'>
        {auth.status === 'signedOut' && <SignIn />}
        {auth.status === 'signedIn' && <Tracker key={auth.uid} />}
      </div>
    </Wrapper>
  );
}
