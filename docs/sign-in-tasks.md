# Sign-in tasks: Google and Apple

How to replace Firebase Anonymous Auth with real sign-in: **Sign in with Apple**
and **Sign in with Google** in all three apps (web, iOS and Android). First the
decisions, then the setup you do by hand in the Firebase, Google Cloud, Apple
Developer and Xcode consoles, then the build tasks, in order, one per Claude
conversation, then the rollout.

Paths are relative to the repo root.

## Why this touches everything

Today every request is authorized by an anonymous uid that lives in one browser
or app install (see "Identity" in `docs/data-model.md`). Moving to Google and
Apple changes who a user is, so it's a contract change: by the rule in
`AGENTS.md`, it updates `firebase/firestore.rules` and its tests,
`docs/data-model.md`, and all three clients together.

The Firestore documents themselves don't change. `ownerUid`, `playerUid` and
`gmUid` still hold a Firebase Auth uid; only how that uid is obtained changes.
No user profile document is added, and names are still typed into each Game and
Character.

The app isn't live yet, so everything in Firestore today is test data made by
anonymous users. None of it is kept: there's no migration, and the rollout
deletes it.

## How each provider works on each platform

A Google account, or an Apple ID, signs in to the same Firebase user on every
platform: Google gives one account ID everywhere, and Apple gives one user ID to
every app and Services ID in the same developer team.

| Platform | Sign in with Apple                                                                                                                   | Sign in with Google                                                                                    |
| -------- | ------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------ |
| Web      | `OAuthProvider('apple.com')` with `signInWithPopup`                                                                                  | `GoogleAuthProvider` with `signInWithPopup`                                                            |
| iOS      | native sheet: `SignInWithAppleButton` (AuthenticationServices), then `OAuthProvider.appleCredential(withIDToken:rawNonce:fullName:)` | GoogleSignIn-iOS package (a web sheet), then `GoogleAuthProvider.credential(withIDToken:accessToken:)` |
| Android  | Apple's web page in a Custom Tab: `OAuthProvider.newBuilder("apple.com")` with `startActivityForSignInWithProvider`                  | native sheet: Credential Manager, then `GoogleAuthProvider.getCredential(idToken, null)`               |

App Store guideline 4.8 lets an iOS app offer Google only alongside a
privacy-focused option such as Sign in with Apple, which this plan does.

## Decisions

Task 1 writes these into `docs/requirements.md`, which every later task follows.

- **D1. Sign-in is required.** Confirmed. There is no anonymous fallback. Signed
  out, the app shows Home with "Sign in with Apple" and "Sign in with Google"
  buttons in place of the Games and Characters lists, Apple first in every app,
  both the same size. License & Credits, How To Play and the web's Privacy
  Policy page stay readable while signed out. Every other screen needs a
  signed-in user.
- **D2. Anonymous data isn't kept.** Confirmed. The apps never link an anonymous
  user to Google or Apple; they always sign in fresh. A browser or install that
  still holds an old anonymous session counts as signed out, and signing in
  replaces that session. The rollout deletes every existing document and
  anonymous user (R3).
- **D3. One account per email address.** Confirmed, and it's the Firebase
  default. Google and Apple sign-ins with the same email are the same person, so
  Firebase refuses to create a second account
  (`account-exists-with-different-credential`). Every app offers both providers,
  so the user resolves it where they are: sign in with the other provider, then
  link this one. Every app can link the provider not yet linked, so a user with
  both linked can sign in either way. Apple's "Hide My Email" relay addresses
  never collide, so those users link by hand if they want to.
- **D4. A new Account screen in every app.** Confirmed. It's opened from an
  "Account" link at the end of Home's footer, after How To Play, shown only
  while signed in, and shows how the user is signed in (providers and email), a
  button to link the provider not yet linked (D3), a **Sign Out** button and a
  **Delete Account** button (D5). Like every screen but Home, it has a Back
  arrow and the License & Credits and How To Play footer. It needs a signed-in
  user: signing out or deleting the account from it returns Home.
  - **Web:** `web/src/pages/account.tsx`, at `/account`.
  - **iOS:** `Views/AccountView.swift` and `Views/AccountViewModel.swift`,
    pushed as `Route.account`.
  - **Android:** `ui/account/AccountScreen.kt` and
    `ui/account/AccountViewModel.kt`, at `Route.Account`.
- **D5. Account deletion is in every app.** Confirmed. The App Store (guideline
  5.1.1(v)) and Google Play both require apps that create accounts to let users
  delete them in the app, and Play also requires a web link for deletion
  requests, which the web app serves. Deleting removes every Game and Character
  the user owns, using the existing write sequences, then deletes the Firebase
  Auth user. Deleting the user needs a recent sign-in, so each app asks the user
  to sign in again first, with a provider they have linked. If Apple is linked,
  the app also revokes the Apple token: Apple requires it on iOS, and the web
  and Android apps do it too so an account is deleted the same way everywhere.
- **D6. The rules accept only Google and Apple users.** `signedIn()` requires
  `request.auth.token.firebase.sign_in_provider` to be `google.com` or
  `apple.com`, so anonymous requests are denied. There are no released installs
  or real users to protect, so the rules change with the docs at the start of
  the branch and deploy when the branch merges. Until then, the live rules
  already accept any signed-in user, so the new clients work against them during
  development.
- **D7. Web uses popups, not redirects.** Confirmed. `signInWithPopup`,
  `linkWithPopup` and `reauthenticateWithPopup` work with the current
  `authDomain` (`trackerheart-ed2ae.firebaseapp.com`). `signInWithRedirect`
  breaks in Safari and other browsers that block third-party storage unless the
  `authDomain` is the site's own domain, which would need Firebase Hosting or a
  proxy.

### User-facing text

Task 1 adds these to `docs/requirements.md` so all three apps use the same
words.

| Where                       | Text                                                                                                                                        |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| Home, signed out            | "Sign in to track your Games and Characters."                                                                                               |
| Buttons                     | "Sign in with Apple", "Sign in with Google" (each in its provider's official style)                                                         |
| Sign-in failed              | "Unable to sign in, please try again."                                                                                                      |
| Sign-in cancelled           | nothing; the user closed the popup, sheet or browser tab                                                                                    |
| D3 conflict                 | "This email is already used with <other provider>. Sign in with <other provider>, then link <this provider> from your Account."             |
| Home footer link            | "Account"                                                                                                                                   |
| Account                     | "Signed in with <provider> as <email>"                                                                                                      |
| Link buttons                | "Link Apple to Google account", "Link Google to Apple account"; on success "<provider> linked."                                                                                |
| Link conflict               | "That <provider> account already has its own Trackerheart account. To link it here, sign in with <provider> and delete that account first." |
| Delete Account confirmation | "Delete your account and all your Games and Characters? This cannot be undone."                                                             |
| Delete failed               | "Error deleting, please try again."                                                                                                         |

## Branch and commits

Do all the work on one branch, with one commit per task, so each step can be
reviewed and reverted on its own:

```sh
git switch main && git pull
git switch -c sign-in-providers
```

- Commit after each task with the repo's usual prefix (`docs:`, `web:`, `ios:`,
  `android:`, `firebase:`, `all:`), for example
  `web: sign in with Google and Apple`.
- Keep `main` deployable: the web site and the rules deploy from `main`, so
  nothing on this branch goes live until it merges.
- Rebase on `main` before merging if `main` has moved, and merge without
  squashing so the per-task history survives.
- Never commit Apple's `.p8` private key or any OAuth client secret. Firebase
  config files (`google-services.json`, `GoogleService-Info.plist`) are fine to
  commit, as before.

## Part 1: Setup (for you, not Claude)

Do these once, in order. Claude can't click through the consoles or Xcode's
package and capability editors, but you can ask it about any step.

### S1. Google provider in Firebase

1. [Firebase console](https://console.firebase.google.com), project
   **trackerheart-ed2ae** › **Authentication › Sign-in method › Add new provider
   › Google**. Enable it, set the public-facing name to `Trackerheart` and pick
   a support email. Save.
2. Open the Google provider again and note the **Web client ID**. Android uses
   it as the server client ID, and the `google-services` plugin exposes it as
   the `default_web_client_id` string resource once `google-services.json` is
   re-downloaded (S4).
3. In [Google Cloud console](https://console.cloud.google.com) for the same
   project, **APIs & Services › OAuth consent screen** (or **Google Auth
   Platform › Branding**): set the app name, logo and support email, the home
   page to `https://trackerheart.com`, and the authorized domains to
   `trackerheart.com` and `trackerheart-ed2ae.firebaseapp.com` (the `authDomain`
   the sign-in popups run on). Users see this on the Google sign-in sheet. Leave
   the app in **Testing** and add your own Google accounts under **Audience ›
   Test users**, since only those can sign in until it's published. The privacy
   policy URL comes later: task 3 builds the page, and step R5 of the rollout
   adds `https://trackerheart.com/privacy` here once it's live and publishes the
   app (from Testing to In production).

### S2. Apple Developer and Apple provider in Firebase

Needs a paid Apple Developer Program membership.

1. [Apple Developer](https://developer.apple.com/account) › **Certificates,
   Identifiers & Profiles › Identifiers**: open the App ID
   `com.trackerheart.TrackerHeart`, enable **Sign in with Apple**, save.
2. **Identifiers › + › Services IDs**: create one for the web and Android, for
   example `com.trackerheart.web`. Enable Sign in with Apple and configure it
   with the primary App ID above, domain `trackerheart-ed2ae.firebaseapp.com`,
   and return URL `https://trackerheart-ed2ae.firebaseapp.com/__/auth/handler`.
   Android's Apple sign-in runs through the same web page and return URL, so it
   needs nothing more from Apple. `trackerheart.com` isn't needed here: the
   popup runs on the `authDomain`, not the site's domain (D7).
3. **Keys › +**: create a key with Sign in with Apple enabled, tied to the
   primary App ID. Download the `.p8` file (Apple allows only one download) and
   store it in a password manager, not the repo. Note the **Key ID** and your
   **Team ID**.
4. Firebase console › **Authentication › Sign-in method › Add new provider ›
   Apple**. Enable it and fill in the Services ID, Team ID, Key ID and private
   key from steps 2–3. The native iOS flow needs only the App ID; the web and
   Android flows need the rest.

### S3. Web authorized domains

Firebase console › **Authentication › Settings › Authorized domains**: check
that `localhost` and `trackerheart-ed2ae.firebaseapp.com` are listed, and add
the production domain `trackerheart.com` and any preview-deploy domain you test
on (for example Netlify's). Sign-in popups fail on unlisted domains. The site
has no `www.` prefix, so don't add `www.trackerheart.com` unless it serves the
app rather than redirecting.

### S4. Android signing fingerprints

Google sign-in on Android checks the app's signing certificate, and Firebase's
browser-based Apple flow on Android needs it too.

1. From `android/`, run `./gradlew signingReport` and copy the **SHA-1** and
   **SHA-256** of the `debug` variant.
2. Firebase console › **Project settings › General › Trackerheart Android › Add
   fingerprint**: add both.
3. Download `google-services.json` again and replace `android/app/`'s copy. It
   now holds `oauth_client` entries. Commit it as part of task 12.
4. Before release, add the fingerprints of the upload key and of Play App
   Signing's key too (Play Console › **Test and release › App integrity**), or
   sign-in fails in builds installed from Play.

### S5. Xcode

1. Open `ios/Trackerheart/Trackerheart.xcodeproj`, select the **Trackerheart**
   target › **Signing & Capabilities › + Capability › Sign in with Apple**.
   Xcode creates `Trackerheart.entitlements`.
2. Firebase console › **Project settings › General › Trackerheart iOS**:
   download `GoogleService-Info.plist` again (after S1, so it has `CLIENT_ID`
   and `REVERSED_CLIENT_ID`) and replace the copy in the app target.
3. Target › **Info › URL Types › +**: set **URL Schemes** to the
   `REVERSED_CLIENT_ID` value from that plist. Google's sign-in sheet returns to
   the app through it.
4. **File › Add Package Dependencies…**:
   `https://github.com/google/GoogleSignIn-iOS`, adding the **GoogleSignIn**
   product to the Trackerheart target. Keep the latest version.
5. Commit all of this as part of task 8.
6. To test Sign in with Apple on a simulator, sign in to an Apple ID in the
   simulator's Settings app. A real device is more reliable.

### S6. Leave Anonymous on until the merge

Keep **Anonymous** enabled in Authentication › Sign-in method until step R2 of
the rollout. The apps on `main` still sign in anonymously, so turning it off
early breaks them for anyone testing from `main`.

## Part 2: Build tasks

### How to work through this list

For you:

- Start a new Claude conversation for each task, so each begins with a clear
  context and loads the docs fresh. Docs, Firebase and web tasks run in VS Code,
  iOS tasks in Xcode, Android tasks in Android Studio.
- Paste the task's prompt, followed by the standing instruction below.
- After each task, run the app and check the "Check" line if there is one. Read
  the diff, then commit on the `sign-in-providers` branch before starting the
  next task.

Standing instruction to add to every prompt:

> Follow AGENTS.md and the docs it lists, and docs/sign-in-tasks.md. We're on
> the sign-in-providers branch. If anything seems to need a change to the
> Firestore schema or rules beyond what docs/sign-in-tasks.md describes, stop
> and ask me instead. Before you finish, run the tests for the folder you
> changed and fix any failures. When you finish, tick this task's checkbox in
> docs/sign-in-tasks.md.

For Claude: work only on the task you're given. Tick its checkbox when it's
complete, and don't start the next task. The web app is the reference: build it
first, and where a native app and the web disagree, the web app and the docs
win; mention the difference.

### Phase 1: Spec and contract

- [x] **1. Update the spec (docs only)**

  > Write the decisions and user-facing text in docs/sign-in-tasks.md into the
  > docs, without changing any code. In docs/requirements.md: replace the "No
  > accounts" bullet with the sign-in requirements (both providers in every app
  > and in which order, that an old anonymous session counts as signed out, the
  > D3 conflict and linking, signing out, deleting an account); describe Home's
  > signed-out state and its Account link; add an Account screen section as D4
  > describes; say which screens work while signed out; add the new messages
  > under Status messages and the new dialogs under Confirmation dialogs. In
  > docs/data-model.md, rewrite "Identity" for Google and Apple users and add a
  > "Deleting an account" write sequence built from the existing Game and
  > Character deletes. In docs/monorepo-plan.md, add the new auth files and the
  > Account screen's files from D4 to the porting map, add deleteAccountData and
  > the sign-in, link and sign-out functions to "Functions the repository must
  > mirror", and replace "Identity is per device" under "Things to know". List
  > anything in docs/sign-in-tasks.md that you found ambiguous.

- [x] **2. Rules and rules tests**

  > Change signedIn() in firebase/firestore.rules so a request needs
  > request.auth.token.firebase.sign_in_provider to be google.com or apple.com,
  > as D6 says, and update the comment at the top of the file. In
  > firebase/tests, create every authenticated context with Google or Apple
  > token options, using both providers across the tests, and add deny tests for
  > an anonymous user on each collection. Check that "Identity" in
  > docs/data-model.md matches. Run cd firebase && npm test. Don't deploy; the
  > rules deploy at the merge.

### Phase 2: Web

- [x] **3. Web privacy policy page**

  > Add a Privacy Policy page at web/src/pages/privacy.tsx (/privacy), styled
  > like License & Credits, with the usual Back arrow and footer. Draft the
  > policy from what the apps actually do, and read the code to confirm it
  > rather than assuming: Firebase Authentication stores each user's Google or
  > Apple account ID, email address and linked providers; Firestore stores the
  > Games and Characters they create, including the names they type; Game
  > Masters see the Characters that join their Games, and players see their
  > Game's name, GM name and Fear; there are no ads, analytics or sale of data;
  > Google (Firebase) processes the data, and the site's host keeps its usual
  > request logs; deleting the account from the Account screen deletes the
  > user's data; and how to contact us, with a placeholder I'll fill in. Give it
  > a "Last updated" date. Add it to docs/requirements.md as its own screen,
  > linked from the sign-in panel and the Account screen; tasks 5 and 6 add
  > those links. Add a page test and its state to `web/__tests__/a11y.test.tsx`.
  > List anything in the draft I should check with a lawyer or decide myself.
  >
  > Check: /privacy renders on localhost and on a preview deploy.

- [x] **4. Web auth module**

  > Move sign-in out of web/src/utils/firestore.ts into web/src/utils/auth.ts.
  > It exposes: subscribeToAuth (from onAuthStateChanged, reporting signed out,
  > or signed in with uid, linked providers and email, and treating an anonymous
  > user as signed out); signInWithApple and signInWithGoogle, with
  > signInWithPopup; linkProvider, with linkWithPopup, for linking the other
  > provider (D3); and signOut. Never link to an anonymous user (D2). Map
  > auth/account-exists-with-different-credential to the D3 message, naming the
  > provider the email already uses, and treat auth/popup-closed-by-user and
  > auth/cancelled-popup-request as a silent cancel. ensureSignedIn no longer
  > signs in: it waits for authStateReady and returns the signed-in user's uid,
  > or rejects with a NotSignedInError. Unit-test it with firebase/auth mocked
  > through a jest.mock factory. No UI yet.

- [x] **5. Web sign-in UI and gating**

  > Add a useAuth hook and an auth context in _app.tsx. Home shows the
  > signed-out message and the "Sign in with Apple" and "Sign in with Google"
  > buttons in place of the lists, following each provider's button branding
  > guidelines, and lists the user's Games and Characters once signed in,
  > refetching when the uid changes. The Game and Character pages, new and
  > existing, show the same sign-in panel in place of their content while signed
  > out and stay on the page after sign-in. The sign-in panel links to the
  > Privacy Policy page (task 3). License & Credits, How To Play and Privacy
  > Policy work while signed out. While the auth state is unknown, show neither
  > the sign-in panel nor the lists, and show nothing in each Home list until
  > its first fetch finishes, as "Before the sign-in state is known" and Home's
  > "Loading" in docs/requirements.md describe. Show the failure toast on
  > errors. Signing out in one tab signs out every tab, so update the comment in
  > useDraft.ts. Add component and page tests, and the signed-out state to
  > `web/__tests__/a11y.test.tsx`.
  >
  > Check: on localhost, a browser that used the app anonymously shows the
  > signed-out Home, and signing in with either provider starts with empty
  > lists.

- [x] **6. Web Account screen and account deletion**

  > Add the Account page at web/src/pages/account.tsx and its "Account" link on
  > Home, as D4 and docs/requirements.md describe: the providers and email, a
  > button to link whichever of Apple or Google isn't linked yet, Sign Out,
  > Delete Account, and a link to the Privacy Policy page. Signed out, the page
  > goes Home. Add deleteAccountData to firestore.ts following the "Deleting an
  > account" sequence in docs/data-model.md. Delete Account confirms with
  > ConfirmDialog, reauthenticates with reauthenticateWithPopup for a linked
  > provider, deletes the data, revokes the Apple token if Apple is linked
  > (check that revokeAccessToken in firebase/auth does this, and tell me if it
  > doesn't), deletes the Firebase user, and returns Home signed out. Add page
  > tests, and the Account page's states (including the open Delete dialog) to
  > `web/__tests__/a11y.test.tsx`.

- [ ] **7. Web How To Play and check**

  > Update web/src/pages/how-to-play.tsx with a first step for signing in, and
  > tell me which screenshots in web/public/how-to-play/ need retaking and how,
  > following the Rowan and Jules example. Then help me check the web app end to
  > end on a preview deploy: sign in with each provider, link the other, trigger
  > the D3 conflict, sign out and back in, and delete a test account.

### Phase 3: iOS

- [ ] **8. iOS auth service**

  > Commit the Xcode changes from setup S5. Replace Data/SignIn.swift's
  > anonymous sign-in with an auth service behind a protocol, so tests can fake
  > it. It publishes the auth state (signed out, or signed in with uid, linked
  > providers and email; an anonymous user counts as signed out). It offers
  > signInWithApple from an ASAuthorizationAppleIDCredential, using a random
  > nonce whose SHA-256 goes in the request and
  > OAuthProvider.appleCredential(withIDToken:rawNonce:fullName:), and
  > signInWithGoogle through GIDSignIn (configured with the plist's CLIENT_ID,
  > with the URL scheme handled in onOpenURL) and
  > GoogleAuthProvider.credential(withIDToken:accessToken:). Add link(with:) for
  > linking the other provider, and signOut, which also signs out of GIDSignIn.
  > Always sign in fresh; never link to an anonymous user (D2). Map
  > accountExistsWithDifferentCredential to the D3 message. ensureSignedIn no
  > longer signs in; it throws notSignedIn when there's no signed-in user.
  > Update SignInTests. No UI yet.

- [ ] **9. iOS sign-in UI and gating**

  > Put the auth state in the environment as an @Observable model. HomeView
  > shows the signed-out message, a SignInWithAppleButton (white style on the
  > purple background) and a "Sign in with Google" button following Google's
  > branding guidelines, the same size and in the web's order, in place of the
  > lists, and loads the lists once signed in. Signing out clears the
  > NavigationStack path back to Home. Show failures through StatusMessage and
  > ignore ASAuthorizationError.canceled and GIDSignInError.canceled. Under the
  > sign-in buttons, add a "Privacy Policy" link, as on the web, that opens
  > https://trackerheart.com/privacy in Safari with a SwiftUI Link. Keep the URL
  > in one constant. Consider whether Firestore's local cache should be cleared
  > on sign-out so the next user on the device can't see the last user's cached
  > documents, and tell me what you chose.
  >
  > Check: on a device that used the app anonymously, Home shows signed out, and
  > signing in with either provider starts with empty lists.

- [ ] **10. iOS Account screen and account deletion**

  > Add Route.account, AccountView and AccountViewModel, with the "Account" link
  > on Home, as D4 and docs/requirements.md describe, matching the web Account
  > page, including linking the other provider. Add deleteAccountData to the
  > Repository protocol, FirebaseRepository, InMemoryRepository and
  > FakeRepository. Delete Account confirms, then asks the user to sign in again
  > with a linked provider and reauthenticates. If Apple is linked, get a fresh
  > authorization code from Sign in with Apple and call
  > Auth.auth().revokeToken(withAuthorizationCode:). Then delete the data,
  > delete the Firebase user, and return Home signed out. Add a "Privacy Policy"
  > link to the Account screen, as on the web, using the link and URL constant
  > from task 9. Add view model tests.

- [ ] **11. iOS tests and How To Play**

  > Give -useInMemoryRepository an in-memory auth service that starts signed in,
  > plus a -signedOut launch argument that starts signed out with fake Apple and
  > Google sign-ins. Update the UI tests and add one that signs in with each
  > provider from Home. Update HowToPlayView's walkthrough with a sign-in step
  > and tell me which HowToPlay screenshots to retake. Make sure ⌘U passes.

### Phase 4: Android

- [ ] **12. Android dependencies and auth provider**

  > Commit the new google-services.json from setup S4. Add
  > androidx.credentials:credentials, credentials-play-services-auth and
  > com.google.android.libraries.identity.googleid to the version catalog.
  > Rework the AuthProvider interface in data/SignIn.kt: an auth state Flow
  > (signed out, or signed in with uid, linked providers and email; anonymous
  > counts as signed out); signInWithGoogle(idToken); signInWithApple, through
  > OAuthProvider.newBuilder("apple.com") and
  > startActivityForSignInWithProvider, checking getPendingAuthResult first in
  > case the app was killed while the Custom Tab was open; linking the other
  > provider (linkWithCredential for Google, startActivityForLinkWithProvider
  > for Apple); signOut, which also calls
  > CredentialManager.clearCredentialState; and the D3 error. Always sign in
  > fresh; never link to an anonymous user (D2). ensureSignedIn no longer signs
  > in; it throws when there's no signed-in user. Both flows need an Activity,
  > so put the Credential Manager call (GetSignInWithGoogleOption with
  > default_web_client_id) and the Apple activity call behind a small helper the
  > UI layer calls. Update SignInTest. No screens yet.

- [ ] **13. Android sign-in UI and gating**

  > Expose the auth state from the AppContainer as a StateFlow. HomeScreen shows
  > the signed-out message and the "Sign in with Apple" and "Sign in with
  > Google" buttons, following each provider's branding guidelines, the same
  > size and in the web's order, in place of the lists, and loads the lists once
  > signed in. Signing out pops the back stack to Home. Show failures through
  > the Snackbar. Treat GetCredentialCancellationException and closing Apple's
  > Custom Tab as a silent cancel. Handle NoCredentialException (no Google
  > account on the device) with the failure message. Under the sign-in buttons,
  > add a "Privacy Policy" link, as on the web and iOS, that opens
  > https://trackerheart.com/privacy in the browser with LocalUriHandler. Keep
  > the URL in one constant. Decide on Firestore's cache on sign-out the same
  > way the iOS app did, and compare.
  >
  > Check: on an emulator that used the app anonymously, Home shows signed out,
  > and signing in with either provider starts with empty lists.

- [ ] **14. Android Account screen and account deletion**

  > Add Route.Account, AccountScreen and AccountViewModel in ui/account/, with
  > the "Account" link on Home, as D4 and docs/requirements.md describe,
  > matching the web Account page and the iOS Account screen. Add
  > deleteAccountData to Repository, FirebaseRepository, InMemoryRepository and
  > FakeRepository. Delete Account confirms, then reauthenticates with a linked
  > provider (a fresh Google ID token, or
  > startActivityForReauthenticateWithProvider for Apple). If Apple is linked,
  > revoke its token; check whether the Firebase Android SDK can do this
  > (revokeAccessToken) and tell me if it can't. Then delete the data, delete
  > the Firebase user, clear the credential state and return Home signed out.
  > Add a "Privacy Policy" link to the Account screen, as on the web and iOS,
  > using the link and URL constant from task 13. Add ViewModel tests.

- [ ] **15. Android tests and How To Play**

  > Give the instrumented tests an in-memory AuthProvider in the debug source
  > set that starts signed in, with a way for a test to start signed out and
  > sign in with fake Apple and Google accounts. Update the UI tests and add one
  > that signs in with each provider from Home. Update HowToPlayScreen's
  > walkthrough with a sign-in step and tell me which how_to_play_<step>.png
  > screenshots to retake. Make sure ./gradlew test assembleDebug and ./gradlew
  > connectedDebugAndroidTest pass.

### Phase 5: Cross-check and docs

- [ ] **16. Test across all three apps**

  > Help me run an end-to-end check against the real project. Sign in with the
  > same Google account on the web, iOS and Android and confirm all three show
  > the same Games and Characters; then do the same with one Apple ID. Link
  > Apple to a Google account in one app and confirm signing in with that Apple
  > ID in the other two apps shows the same data. Repeat the original end-to-end
  > check: GM on the web, player on Android, then GM on Android and player on
  > iOS. Try the D3 conflict in each app, sign out on each app, and delete a
  > test account from each. Watch the consoles and Logcat for errors. After the
  > rules deploy (R2), repeat a short version: one save on each app.

- [ ] **17. Update the docs**

  > Update docs/monorepo-plan.md with a short status for this change, and
  > correct the porting map to the files actually used. Update the AGENTS.md
  > files if anything in them is out of date. List anything in
  > docs/requirements.md that turned out to be ambiguous, or where the apps
  > differ, rather than changing it.

## Rollout (for you, after task 17)

There are no real users yet, so the rollout is a cutover rather than a phased
release.

- **R1. Merge.** Rebase `sign-in-providers` on `main`, then merge it without
  squashing.
- **R2. Enforce.** Deploy the rules (`cd firebase && npm run deploy:rules`),
  then disable **Anonymous** in Authentication › Sign-in method.
- **R3. Delete the test data.** This can't be undone, so check the project ID
  first. Delete every document in `Games`, `ShareCodes`, `Characters` and
  `GameCharacters`, from the Firestore console or with
  `firebase firestore:delete --all-collections --project trackerheart-ed2ae`.
  Then delete the anonymous users in Authentication › Users. Delete the test
  Google and Apple accounts too if you want the launch to start empty.
- **R4. Ship the web app.** Deploy from `main`, then on
  `https://trackerheart.com` sign in with each provider and check that
  `/privacy` and `/account` load.
- **R5. Store and privacy paperwork.** The apps now collect an email address and
  a user ID linked to the person:
  - the privacy policy: `https://trackerheart.com/privacy`, live since R4, goes
    in the Google consent screen (S1 step 3), App Store Connect and the Play
    Console. Then publish the Google consent screen from Testing to In
    production, so any Google account can sign in
  - App Store Connect privacy labels: email address and user ID, linked to the
    user, for app functionality
  - Play Console Data safety form: the same, plus the web link for account
    deletion requests (D5), `https://trackerheart.com/account`
- **R6. First native releases.** iOS through TestFlight, then App Store review;
  Android through an internal testing track, then production. Add the Play
  signing fingerprints first (S4 step 4).
