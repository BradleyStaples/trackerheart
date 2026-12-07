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
  "Account" link at the start of Home's footer, before License & Credits, shown
  only while signed in, and shows how the user is signed in (providers and
  email), a button to link the provider not yet linked (D3), a **Sign Out**
  button and a **Delete Account** button (D5). Like every screen but Home, it
  has a Back arrow and the License & Credits and How To Play footer. It needs a
  signed-in user: signing out or deleting the account from it returns Home.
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
| Link buttons                | "Link Apple to Google account", "Link Google to Apple account"; on success "<provider> linked."                                             |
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

  > Add a useAuth hook and an auth context in \_app.tsx. Home shows the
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

- [x] **7. Web How To Play and check**

  > Update web/src/pages/how-to-play.tsx with a first step for signing in, and
  > tell me which screenshots in web/public/how-to-play/ need retaking and how,
  > following the Rowan and Jules example. Then help me check the web app end to
  > end on a preview deploy: sign in with each provider, link the other, trigger
  > the D3 conflict, sign out and back in, and delete a test account.

### Phase 3: iOS

- [x] **8. iOS auth service**

  > Replace Data/SignIn.swift's anonymous sign-in with an auth service behind a
  > protocol, so tests can fake it. It publishes the auth state (signed out, or
  > signed in with uid, linked providers and email; an anonymous user counts as
  > signed out). It offers signInWithApple from an
  > ASAuthorizationAppleIDCredential, using a random nonce whose SHA-256 goes in
  > the request and
  > OAuthProvider.appleCredential(withIDToken:rawNonce:fullName:), and
  > signInWithGoogle through GIDSignIn (configured with the plist's CLIENT_ID,
  > with the URL scheme handled in onOpenURL) and
  > GoogleAuthProvider.credential(withIDToken:accessToken:). Add link(with:) for
  > linking the other provider, and signOut, which also signs out of GIDSignIn.
  > Always sign in fresh; never link to an anonymous user (D2). Map
  > accountExistsWithDifferentCredential to the D3 message. ensureSignedIn no
  > longer signs in; it throws notSignedIn when there's no signed-in user.
  > Update SignInTests. No UI yet.

- [x] **9. iOS sign-in UI and gating**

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

- [x] **10. iOS Account screen and account deletion**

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

- [x] **11. iOS tests and How To Play**

  > Give -useInMemoryRepository an in-memory auth service that starts signed in,
  > plus a -signedOut launch argument that starts signed out with fake Apple and
  > Google sign-ins. Update the UI tests and add one that signs in with each
  > provider from Home. Update HowToPlayView's walkthrough with a sign-in step
  > and tell me which HowToPlay screenshots to retake. Make sure ⌘U passes.

### Phase 4: Android

- [x] **12. Android dependencies and auth provider**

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

- [x] **13. Android sign-in UI and gating**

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

- [x] **14. Android Account screen and account deletion**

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

- [x] **15. Android tests and How To Play**

  > Give the instrumented tests an in-memory AuthProvider in the debug source
  > set that starts signed in, with a way for a test to start signed out and
  > sign in with fake Apple and Google accounts. Update the UI tests and add one
  > that signs in with each provider from Home. Update HowToPlayScreen's
  > walkthrough with a sign-in step and tell me which how*to_play*<step>.png
  > screenshots to retake. Make sure ./gradlew test assembleDebug and ./gradlew
  > connectedDebugAndroidTest pass.

### Phase 5: Cross-check and docs

- [x] **16. Test across all three apps**

  > Help me run an end-to-end check against the real project. Sign in with the
  > same Google account on the web, iOS and Android and confirm all three show
  > the same Games and Characters; then do the same with one Apple ID. Link
  > Apple to a Google account in one app and confirm signing in with that Apple
  > ID in the other two apps shows the same data. Repeat the original end-to-end
  > check: GM on the web, player on Android, then GM on Android and player on
  > iOS. Try the D3 conflict in each app, sign out on each app, and delete a
  > test account from each. Watch the consoles and Logcat for errors. After the
  > rules deploy (R2), repeat a short version: one save on each app.

- [x] **17. Update the docs**

  > Update docs/monorepo-plan.md with a short status for this change, and
  > correct the porting map to the files actually used. Update the AGENTS.md
  > files if anything in them is out of date. List anything in
  > docs/requirements.md that turned out to be ambiguous, or where the apps
  > differ, rather than changing it.

## Rollout (for you, after task 17)

There are no real users yet, so the rollout is a cutover rather than a phased
release: merge, lock the backend to Google and Apple users, wipe the test data,
check the web app, then do the store paperwork and the first iOS and Android
releases.

Plan on an afternoon for R1 to R4. R5 and R6 take longer: Apple and Google
review each app, usually within a few days, and a new personal Google Play
account must run a closed test for 14 days before it can publish (R6).

Console menus get renamed and moved from time to time. If a path below doesn't
match what you see, search the console for the page's name.

### Before you start

Do these first, since some of them take days:

1. **Google Play developer account.** If you don't have one, sign up at
   [play.google.com/console](https://play.google.com/console). It costs a
   one-time US$25, and Google verifies your identity, which can take a few days.
   Note whether it's a **personal** or an **organization** account: a personal
   account created after November 2023 must run a closed test with at least 12
   testers for 14 days in a row before it can publish to production (R6, Android
   step 9). Start lining up those testers now.
2. **Apple Developer Program.** You joined it for S2. Check in
   [App Store Connect](https://appstoreconnect.apple.com) that you can sign in
   and that **Agreements, Tax, and Banking** shows the Free Apps agreement as
   active. A free app needs no tax or banking details.
3. **Firebase CLI.** It's installed in `firebase/` as a dev dependency. Sign in
   and check which project it's aimed at:

   ```sh
   cd firebase
   npm install
   npx firebase login        # opens a browser; sign in with the project owner's Google account
   npx firebase use          # must print trackerheart-ed2ae
   ```

4. **Netlify.** In the Netlify dashboard, open the site › **Site configuration ›
   Build & deploy › Continuous deployment** and check:
   - **Base directory** is `web` (the app moved there in the monorepo change).
   - **Production branch** is `main`.
   - Whether **auto publishing** is on. If it is, pushing to `main` in R1
     deploys the new web app straight away. That's safe: the new web app works
     against both the old and the new rules (D6).
5. **Support email.** The Privacy Policy and both store listings give
   `support@trackerheart.com` as the contact. Send it a test message and check
   it arrives somewhere you read.
6. **A test Google account for reviewers.** Apple and Google reviewers need a
   way to sign in. Create a new Google account just for them (not your own),
   with 2-Step Verification off so a reviewer can sign in with only the
   password. Save its address and password in your password manager.
7. **Password manager entries.** You'll keep these there and never in the repo:
   Apple's `.p8` key (from S2), the reviewers' Google account (step 6), and the
   Android upload keystore and its passwords (R6).

### R1. Merge

1. Check that every test suite passes on `sign-in-providers`:

   ```sh
   cd web && nvm use && npm test && npm run lint && npm run build
   cd ../firebase && npm test
   cd ../android && ./gradlew test assembleDebug
   ```

   Also run ⌘U in Xcode for iOS, and `./gradlew connectedDebugAndroidTest` with
   an emulator running for Android.

2. Run `git status` and commit or discard anything left over, so the working
   tree is clean.
3. Bring the branch up to date with `main`:

   ```sh
   git switch main
   git pull
   git switch sign-in-providers
   git rebase main
   ```

   If `main` hasn't moved, Git says the branch is up to date. If a commit
   conflicts, Git stops on it: fix the files it lists, `git add` them, then
   `git rebase --continue`. `git rebase --abort` puts everything back as it was.

4. If the rebase changed anything, run the tests in step 1 again.
5. Merge without squashing, so each task's commit survives. Either:
   - **Through GitHub:** `git push --force-with-lease origin sign-in-providers`
     (a rebased branch needs a force push; `--force-with-lease` refuses if the
     remote has commits you don't), open a pull request into `main`, and merge
     it with **Create a merge commit** from the merge button's menu, not
     **Squash and merge**.
   - **Locally:**

     ```sh
     git switch main
     git merge --no-ff sign-in-providers
     git push origin main
     ```

6. If Netlify auto-publishes `main`, open the site's **Deploys** tab and wait
   for the new deploy to show **Published**. If the build fails, the previous
   deploy stays live: open the failed deploy to read its log.

### R2. Enforce

After this step, only Google and Apple users can read or write. Nothing released
signs in anonymously, so no one is locked out.

1. Deploy the merged rules:

   ```sh
   git switch main
   git pull
   cd firebase
   npx firebase use          # must print trackerheart-ed2ae
   npm run deploy:rules
   ```

   It checks the rules before uploading them, so a mistake stops the deploy with
   nothing changed. It ends with "Deploy complete!".

2. In the [Firebase console](https://console.firebase.google.com) › **Firestore
   Database › Rules**, check that the editor shows the new rules (the comment at
   the top describes Google and Apple sign-in) and today's publish time. The
   list of earlier versions beside the editor is how you'd roll back: open the
   previous version and publish it again.
3. **Authentication › Sign-in method › Anonymous**: turn off **Enable**, then
   **Save**. Leave **Apple** and **Google** enabled.
4. Do the short re-check from task 16: sign in on the web, iOS and Android and
   save one change in each. If saves fail, roll the rules back (step 2) and turn
   Anonymous back on, then find out why before trying again.

### R3. Delete the test data

This can't be undone, and Firestore has no backups unless you set them up.

1. Optional, if you want the launch to start empty: in each app, sign in with
   each test Google account and Apple ID you used, and use **Delete Account** on
   the Account screen. Doing it in the app, not the console, also tests the
   delete flow and revokes the Apple token. (Deleting an Apple-ID user in the
   console leaves Trackerheart listed on that Apple ID; remove it on an iPhone
   under **Settings › your name › Sign-In & Security › Sign in with Apple**.)
2. Delete every Firestore document that's left. That's the four collections
   `Games`, `ShareCodes`, `Characters` and `GameCharacters`:

   ```sh
   cd firebase
   npx firebase use          # must print trackerheart-ed2ae
   npx firebase firestore:delete --all-collections --project trackerheart-ed2ae
   ```

   It asks for confirmation; answer yes. Or, in the console, **Firestore
   Database › Data**, open each collection's ⋮ menu › **Delete collection**.

3. Refresh **Firestore Database › Data** and check that no collections are left.
4. **Authentication › Users**: delete the anonymous users. They show
   `(anonymous)` in the **Identifier** column, with no provider icon. Tick them
   and delete the selected users. If there are too many pages to do by hand, ask
   Claude for a short Firebase Admin SDK script that deletes every user with no
   linked provider.

### R4. Ship and check the web app

If R1 published the site, this step is the check. Otherwise, deploy it now:
Netlify › the site › **Deploys › Trigger deploy › Deploy site**, and wait for
**Published**.

In a private browser window on `https://trackerheart.com`:

1. Signed out, Home shows "Sign in with Apple" and "Sign in with Google" and a
   Privacy Policy link. `/privacy`, `/license` and `/how-to-play` load, and
   `/account` goes back to Home.
2. Sign in with Google. Both lists are empty. Create a Game and a Character, and
   join the Character to the Game with its Invite Code.
3. Open **Account**: it names Google and your email. Link Apple, sign out, then
   sign in with Apple: the same Game and Character appear.
4. In a second browser, sign in with the same account and check that a save in
   one shows up in the other.
5. If a sign-in popup fails with `auth/unauthorized-domain`, add the domain
   under Firebase's **Authentication › Settings › Authorized domains** (S3).
6. Delete the test account from **Account › Delete Account** if you want the
   launch to start empty.

### R5. Privacy and store paperwork

The apps collect an email address, a user ID (the Firebase uid and the Apple or
Google account ID) and the names users type into Games and Characters. Every
form below must say the same as the Privacy Policy at
`https://trackerheart.com/privacy`.

#### Google sign-in consent screen

1. [Google Cloud console](https://console.cloud.google.com), project
   **trackerheart-ed2ae** › **Google Auth Platform › Branding**. Set **Privacy
   policy link** to `https://trackerheart.com/privacy`, check that **App home
   page** is `https://trackerheart.com`, and **Save**.
2. **Audience**: under **Publishing status: Testing**, choose **Publish app**
   and confirm. The status becomes **In production**, so any Google account can
   sign in, not just the test users from S1.
3. The app only asks for the basic scopes (email, profile and openid), so it
   doesn't need Google's full app verification. Because the consent screen shows
   an app name and logo, Google may still verify the branding first: check
   **Verification Center**, which says whether anything is needed and how long
   it will take (usually a few business days).
4. Sign in on the web with a Google account that isn't on the test-user list to
   confirm it works.

#### App Store Connect

1. [App Store Connect](https://appstoreconnect.apple.com) › **Apps › + › New
   App**:
   - **Platforms:** iOS
   - **Name:** Trackerheart. Names must be unique on the App Store; if it's
     taken, pick a variant such as "Trackerheart for Daggerheart".
   - **Primary language:** English (U.S.)
   - **Bundle ID:** `com.trackerheart.TrackerHeart` (it's in the list because of
     the App ID from S2)
   - **SKU:** any internal ID you like, such as `trackerheart-ios`
   - **User access:** Full Access
2. **App Information**:
   - **Category:** your choice, for example **Utilities**, or **Games** with a
     subcategory such as **Role Playing**.
   - **Content Rights:** say the app contains third-party content (the
     Daggerheart SRD material) and that you have the rights to use it, under the
     Darrington Press Community Gaming License.
   - **Age Rating:** answer the questionnaire. The app has none of the listed
     content, so it should come out at the lowest rating.
3. **App Privacy**:
   - **Privacy Policy URL:** `https://trackerheart.com/privacy`
   - **Data Types › Get Started**, then "Yes, we collect data from this app",
     and tick:
     - **Contact Info › Email Address**
     - **Identifiers › User ID**
     - **User Content › Other User Content**, for the Game, Character, GM and
       player names. It's your call, but the Privacy Policy already says these
       are stored, so declaring them keeps the two in agreement.
   - For each type: used for **App Functionality** only, **linked** to the
     user's identity, and **not** used for tracking.
   - **Publish** the answers.
4. **Pricing and Availability:** price Free, and the countries to sell in.

#### Google Play Console

1. [Play Console](https://play.google.com/console) › **Create app**: app name
   Trackerheart, default language English (United States), **App** or **Game**
   (your choice, as on the App Store), **Free**, and accept the declarations.
2. The app's **Dashboard** lists the setup tasks. Under **Policy and programs ›
   App content**:
   - **Privacy policy:** `https://trackerheart.com/privacy`
   - **App access:** "All or some functionality is restricted". Add
     instructions: "Tap Sign in with Google and use this account", with the
     reviewers' test Google account and password (Before you start, step 6).
   - **Ads:** No.
   - **Content rating:** fill in the questionnaire with the support email.
     Answer the questions about users interacting honestly: a GM sees the names
     and resources of the Characters that join their Game.
   - **Target audience and content:** 13 and over, or 18 and over. Choosing an
     age under 13 brings in Google's Families policies, which the app isn't
     built for.
   - **Data safety:**
     - Collects or shares user data: **Yes**. Encrypted in transit: **Yes**
       (Firebase uses HTTPS).
     - Account creation: users can create an account with **OAuth** (Sign in
       with Google and Apple). Delete account URL:
       `https://trackerheart.com/account`.
     - Data types: **Personal info › Email address**, **Personal info › User
       IDs**, and **App activity › Other user-generated content**. For each:
       collected, **not shared** (Firebase processes it for you, which Play
       doesn't count as sharing), not processed ephemerally, required, and used
       for **App functionality** and **Account management**.
     - Users can ask for their data to be deleted: **Yes**.
   - Government apps, financial features, health, and news: **No** or none.
3. **Grow users › Store presence › Main store listing:** short description (up
   to 80 characters), full description (up to 4,000), app icon (512×512 PNG),
   feature graphic (1024×500 PNG or JPEG), and at least 2 phone screenshots.
   **Store settings:** category, and `support@trackerheart.com` as the contact
   email.
4. **Device catalog** (under **Test and release › Reach and devices**): filter
   to tablets, select them all and **Exclude** them, since the app is phones
   only (see Mobile layout in `docs/requirements.md`).

### R6. First native releases

Release builds use the real Firebase project: the in-memory repository and auth
exist only in debug builds. Both platforms need a new build number for every
upload, even of the same version.

#### iOS: TestFlight, then the App Store

1. In Xcode, **Trackerheart target › General › Identity**: **Version** is 1.0
   and **Build** is 1 for the first upload. Raise **Build** by one before every
   later upload.
2. Select the **Trackerheart** scheme and, as the run destination, **Any iOS
   Device (arm64)**.
3. **Product › Archive**. When it finishes, the Organizer opens with the archive
   selected.
4. **Distribute App › App Store Connect › Distribute**. Xcode signs it with your
   team (automatic signing) and uploads it.
5. App Store Connect › the app › **TestFlight**. The build shows **Processing**
   for 15 minutes to an hour, and Apple emails you when it's ready. If it says
   **Missing Compliance**, choose **Manage** and answer that the app uses only
   standard encryption that's exempt from export documentation (it only talks to
   Firebase over HTTPS). To skip this question in later uploads, add
   `ITSAppUsesNonExemptEncryption` set to `NO` to the app's `Info.plist`.
6. **TestFlight › Internal Testing › +**: create a group, add yourself, and add
   the build. Install the **TestFlight** app on your iPhone, accept the invite,
   and install Trackerheart from it.
7. On that build, sign in with Apple and with Google, check your data matches
   the web, and try Delete Account on a test account. Sign in with Apple only
   fully works in a signed build like this one, not in the simulator.
8. **App Store** tab › **iOS App 1.0**:
   - **Screenshots:** the 6.9-inch iPhone size (1320×2868 pixels portrait). Run
     the app in the largest iPhone simulator and save screenshots with ⌘S. The
     app is iPhone only, so no iPad screenshots are needed.
   - **Promotional Text** (optional), **Description**, **Keywords** (up to 100
     characters, comma-separated), **Support URL** (required; a page that leads
     to a way to contact you, such as `https://trackerheart.com/privacy`, which
     gives the support email) and **Copyright** (the year and your name or
     company).
   - **Build:** choose the build you tested in TestFlight.
   - **App Review Information:** tick **Sign-in required** and give the
     reviewers' test Google account. In **Notes**, add that Sign in with Apple
     works with any Apple ID, and how to try the app: create a Game, copy its
     Invite Code, create a Character and join the Game with it.
   - **Version Release:** choose **Manually release this version** for the first
     release, so you decide when it goes live.
9. **Add for Review**, then **Submit for Review**. Review usually takes one to
   three days. If Apple rejects the build, the reason is in **App Review**
   (Resolution Center). Fix it, raise the build number, upload again (steps 3
   and 4), choose the new build, and reply there.
10. Once it's approved, **Release This Version**. It can take up to a day to
    appear in App Store search.

#### Android: internal testing, then production

1. In `android/app/build.gradle.kts`, `versionCode` is 1 and `versionName` is
   "1.0" for the first upload. Raise `versionCode` by one before every later
   upload; Play rejects a bundle that reuses one.
2. Create the upload key and the release bundle. In Android Studio, **Build ›
   Generate Signed App Bundle or APK › Android App Bundle › Next**, then
   **Create new…** under the key store path:
   - Save the key store **outside the repo**, for example
     `~/keys/trackerheart-upload.jks`.
   - Give it a strong password, the key alias `upload`, and a validity of at
     least 25 years.
   - Save the file and both passwords in your password manager. If you lose
     them, Google can reset the upload key, but only through a support request
     that takes days.

   Choose the **release** build variant and **Create**. The bundle is
   `android/app/release/app-release.aab`. Don't commit it.

3. Play Console › **Test and release › Testing › Internal testing › Create new
   release**. The first time, Play asks about app signing: accept **Use
   Google-generated key** (Play App Signing). Play keeps the key that signs what
   users install, and your upload key only proves an upload came from you.
4. Upload `app-release.aab`, add release notes, then **Next › Save and
   publish**. Internal releases are usually available within minutes.
5. Register the release signing keys with Firebase (S4 step 4), or Google and
   Apple sign-in fail in every install from Play:
   1. Play Console › **Test and release › App integrity › App signing**. Copy
      the **SHA-1** and **SHA-256** of both the **App signing key certificate**
      and the **Upload key certificate**.
   2. Firebase console › **Project settings › General › Trackerheart Android ›
      Add fingerprint**: add all four.
   3. Download `google-services.json` again into `android/app/`. If it changed,
      commit it, raise `versionCode`, and build and upload a new bundle (steps 2
      to 4, choosing the existing key store this time).
6. **Internal testing › Testers**: create an email list, add yourself, and save.
   Open the **opt-in link** on your Android phone, accept, and install
   Trackerheart from Play.
7. On that install, sign in with Google and with Apple, check your data matches
   the web, and try Delete Account on a test account.
8. **Organization accounts, and personal accounts made before November 2023,**
   skip to step 10.
9. **Closed test (new personal accounts only).** **Test and release › Testing ›
   Closed testing › Create track**, add at least 12 testers (an email list or a
   Google Group), and roll out the same bundle (**Add from library**). Each
   tester must accept the opt-in link and stay opted in for 14 days in a row.
   Then, on the **Dashboard**, **Apply for production**, and answer the
   questions about your test. Google's answer takes a few days.
10. **Test and release › Production › Create new release › Add from library**,
    pick the bundle you tested, choose the countries and regions under
    **Production › Countries / regions**, then **Next › Save › Go to overview ›
    Send for review**. The first review can take up to a week. When it's
    approved, the release goes live (or waits for you, if **Managed publishing**
    is on under **Publishing overview**).
