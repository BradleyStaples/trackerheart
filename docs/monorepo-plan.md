# Monorepo plan: web, iOS and Android

Trackerheart started as a Next.js web app. This plan adds native iOS and Android
apps in the same repository. Read it before starting work in `ios/` or
`android/`. What each app must do, screen by screen, is in
`docs/requirements.md`.

## Decisions

- **Native apps, not wrappers.** iOS uses **Swift + SwiftUI**; Android uses
  **Kotlin + Jetpack Compose**. No React Native, Capacitor, or Kotlin
  Multiplatform.
- **One folder per app, no JS workspaces.** The three apps share no package
  manager or build tool, so each folder opens directly in its own IDE: VS Code
  for `web/`, Xcode for `ios/`, Android Studio for `android/`.
- **The backend is the shared contract.** The apps can't share code, so they
  stay compatible by reading and writing Firestore the same way. The rules in
  `firebase/firestore.rules` enforce exact fields, value ranges and ownership. A
  client that drifts from the contract gets its writes rejected, so its data
  can't be silently corrupted.
- **Same Firebase project for all three:** `trackerheart-ed2ae`.

## Layout

```
trackerheart/
├─ web/          Next.js app (TypeScript, React, Tailwind, Flowbite)
├─ ios/          Xcode project in ios/Trackerheart/, SwiftUI, Firebase via SPM
├─ android/      Gradle (Kotlin DSL, version catalog), Compose, Firebase BoM
├─ firebase/     firebase.json, .firebaserc, firestore.rules, rules tests
├─ shared/       logos and icon sources, design-tokens.json (copied by hand)
├─ docs/         this plan, data-model.md
└─ .github/      CI workflows, one per folder, filtered by path
```

## Steps and status

### 1. Move the web app into `web/` — done

The web app and its config files moved into `web/`, and the Firebase config
moved into `firebase/`. The root `AGENTS.md` describes the monorepo; the Next.js
agent instructions live in `web/AGENTS.md`. `ios/` and `android/` each have an
`AGENTS.md` that points agents in those IDEs back to this plan. If the site's
host (for example Vercel) builds from the repo, its root directory must be
`web/`.

`web/.nvmrc` pins the Node version; run `nvm use` in `web/` before `npm`
commands. On Apple silicon, use an arm64 build of Node: npm installs native
packages (SWC, Tailwind, `oxc-parser`) for the running Node's architecture, so
installing under an Intel (Rosetta) Node breaks `next dev` on an arm64 one.

The web app's unit tests use Jest with React Testing Library, configured through
`next/jest` in `web/jest.config.mjs`. Run them with `cd web && npm test`. Put
each test next to the file it tests as `<name>.test.ts(x)`, except page tests:
Next.js would treat any file under `src/pages/` as a route, so they go in
`web/__tests__/pages/`, mirroring `src/pages/`. Tests mock `utils/firestore.ts`
and `next/router` rather than running Firebase in jsdom; the Firestore contract
is tested in `firebase/`. Component tests mock the hooks they use instead. Give
`jest.mock` a factory, because automocking loads the real module first, and with
it Firebase.

`web/__tests__/a11y.test.tsx` runs axe-core against every page in each state it
can show, including an open dialog and a visible toast, so accessibility
regressions fail `npm test`. When a page gains a new state, add it there. jsdom
can't compute colors, so color contrast isn't covered; check it by hand against
`docs/web-accessibility-audit.md`.

### 2. Document and test the contract — done

- `docs/data-model.md`: every collection, field and range; server timestamps;
  the share-code format; and the exact multi-document write sequences. Native
  apps implement their repository from this.
- `firebase/tests/firestore.rules.test.mjs`: Firestore emulator tests covering
  every allow and deny path in the rules, plus the batched deletes the apps
  perform. Rules changes are tested once here instead of in each app. Run with
  `cd firebase && npm test` (needs Java 21+; the emulator listens on port 8080).

### 3. Android app (`android/`) — done

The Gradle project is directly in `android/` (`settings.gradle.kts` and
`gradlew` there, the app module in `android/app/`), with package and application
ID `com.trackerheart`, minSdk 26, the Kotlin DSL and a version catalog in
`gradle/libs.versions.toml`. `google-services.json` is in `android/app/`. The
Firebase BoM provides `firebase-auth` and `firebase-firestore`, and Credential
Manager (`androidx.credentials`, with
`com.google.android.libraries.identity.googleid`) provides Sign in with Google.
Sources are under `app/src/main/java/com/trackerheart/`. The app was built
through the tasks in `docs/android-tasks.md`, one per Claude conversation,
ending with an end-to-end check against the web and iOS apps. The porting map
below lists the files it uses.

The unit tests in `app/src/test/` use JUnit, kotlinx-coroutines-test and
Turbine, testing the ViewModels against `FakeRepository`. The Compose UI tests
in `app/src/androidTest/` run under `TrackerheartTestRunner`, which swaps in
`data/InMemoryRepository.kt` and `data/InMemoryAuthProvider.kt` (in the `debug`
source set only) instead of Firebase. The in-memory auth starts signed in, and a
test can start signed out and sign in with fake Apple and Google accounts. No
test talks to the real Firebase project. From `android/`, run
`./gradlew test assembleDebug` for the unit tests and a build, and
`./gradlew connectedDebugAndroidTest` with an emulator running for the UI tests.
The command line needs `JAVA_HOME` set to Android Studio's bundled JDK (see S1
in `docs/android-tasks.md`).

1. In Android Studio, create a project from the **Empty Activity** (Compose)
   template, with the project location set to this repo's `android/` folder (it
   already holds `AGENTS.md`, so Android Studio warns that the folder isn't
   empty; that's fine) and the Kotlin DSL build configuration. Suggested
   package: `com.trackerheart`.
2. In the Firebase console, add an Android app with that package to
   `trackerheart-ed2ae` and download `google-services.json` into `android/app/`.
   Sign-in also needs the app's signing fingerprints (S4 in
   `docs/sign-in-tasks.md`).
3. Add the `com.google.gms.google-services` plugin, the Firebase BoM with
   `firebase-auth` and `firebase-firestore`, and the Credential Manager
   libraries to the version catalog.
4. Build it in the layers below (see "Porting map").
   - `model/`: data classes
   - `data/`: `FirebaseRepository`, with listeners exposed as `Flow`s
   - `ui/`: one Compose screen per page, Navigation Compose, a ViewModel per
     screen, and the shared pieces in `ui/components/` and `ui/theme/`

### 4. iOS app (`ios/`) — done

The Xcode project is in `ios/Trackerheart/` (bundle ID
`com.trackerheart.TrackerHeart`, deployment target iOS 17.6), with
`GoogleService-Info.plist`, the `FirebaseAuth`, `FirebaseFirestore` and
`GoogleSignIn` packages, the Sign in with Apple capability, a URL type for
Google's `REVERSED_CLIENT_ID`, and `FirebaseApp.configure()` at launch. The app
was built through the tasks in `docs/ios-tasks.md`, one per Claude conversation
in Xcode, ending with an end-to-end check against the web app. The porting map
below lists the files it uses.

The unit tests use Swift Testing in `TrackerheartTests/`, testing the view
models against `FakeRepository`. The UI tests in `TrackerheartUITests/` launch
the app with `-useInMemoryRepository`, so they run on
`Data/InMemoryRepository.swift` and `Data/InMemoryAuthService.swift` (debug
builds only) instead of Firebase. The in-memory auth starts signed in; adding
`-signedOut` starts signed out, with fake Apple and Google sign-ins. No test
talks to the real Firebase project. Run them with ⌘U in Xcode.

1. In Xcode, create an **App** project named `Trackerheart` (SwiftUI interface,
   Swift language) and save it in this repo's `ios/` folder, with "Create Git
   repository" unchecked. Xcode creates `ios/Trackerheart/` holding the
   `.xcodeproj` and sources; `ios/AGENTS.md` stays where it is. Deployment
   target iOS 17 or later (for the Observation framework).
2. In the Firebase console, add an iOS app with the project's bundle ID to
   `trackerheart-ed2ae` and add `GoogleService-Info.plist` to the app target.
3. Add `https://github.com/firebase/firebase-ios-sdk` through Swift Package
   Manager with the `FirebaseAuth` and `FirebaseFirestore` products. Call
   `FirebaseApp.configure()` at launch.
4. Build it in the layers below (see "Porting map").
   - `Models/`: `Codable` structs
   - `Data/FirebaseRepository.swift`: async/await, listeners exposed as
     `AsyncThrowingStream`s
   - `Views/`: one SwiftUI view per page, `NavigationStack`, an `@Observable`
     view model per screen

### 5. Sign in with Apple and Google — done

Firebase Anonymous Auth was replaced with Sign in with Apple and Sign in with
Google in all three apps, through the tasks in `docs/sign-in-tasks.md` on the
`sign-in-providers` branch, ending with an end-to-end check across the web, iOS
and Android apps. The rules now accept only `google.com` and `apple.com` users.
Every app has the signed-out Home, the Account screen (linking, Sign Out and
Delete Account) and a sign-in step in How To Play; the web app adds the Privacy
Policy page. The porting map below lists the files each app uses.

The rules deploy, Anonymous Auth is turned off and the old anonymous test data
is deleted at the merge, in the rollout steps at the end of
`docs/sign-in-tasks.md`.

### 6. CI — not started

GitHub Actions workflows filtered by path:

| Path          | Runs                                                  |
| ------------- | ----------------------------------------------------- |
| `web/**`      | `npm ci`, `npm run lint`, `npm test`, `npm run build` |
| `ios/**`      | `xcodebuild test` on a macOS runner                   |
| `android/**`  | `./gradlew lint test assembleDebug`                   |
| `firebase/**` | rules tests against the Firestore emulator            |

## Porting map

The web app is the reference implementation. Its behavior, including the
comments that explain why, is the spec for the native apps.

| Web (`web/src/`)                       | iOS                                                       | Android (`com.trackerheart`)                                    |
| -------------------------------------- | --------------------------------------------------------- | --------------------------------------------------------------- |
| `utils/types.ts`                       | `Models/Game.swift`, `Models/Character.swift`             | `model/Game.kt`, `model/Character.kt`                           |
| `utils/firestore.ts`                   | `Data/FirebaseRepository.swift`                           | `data/FirebaseRepository.kt`                                    |
| `utils/auth.ts`                        | `Data/SignIn.swift`                                       | `data/SignIn.kt`, `data/SignInLauncher.kt`                      |
| `hooks/useAuth.ts`, `AuthContext`      | `Views/AuthModel.swift`                                   | `AppContainer.authState` (`TrackerheartApplication.kt`)         |
| `utils/utils.ts` (`createShareCode`)   | `Data/ShareCode.swift`                                    | `data/ShareCode.kt`                                             |
| `hooks/use*.ts`                        | `Views/<Screen>ViewModel.swift`                           | `ui/<screen>/<Screen>ViewModel.kt`                              |
| `pages/index.tsx`                      | `Views/HomeView.swift`                                    | `ui/home/HomeScreen.kt`                                         |
| `pages/games/new.tsx`, `[id].tsx`      | `Views/GameView.swift` (both)                             | `ui/game/GameScreen.kt` (both)                                  |
| `pages/characters/new.tsx`, `[id].tsx` | `Views/CharacterView.swift` (both)                        | `ui/character/CharacterScreen.kt` (both)                        |
| `components/JoinGame.tsx`              | `Views/CharacterView.swift` (`joinGameForm`)              | `ui/character/CharacterScreen.kt` (`JoinGameForm`)              |
| `pages/account.tsx`                    | `Views/AccountView.swift`, `Views/AccountViewModel.swift` | `ui/account/AccountScreen.kt`, `ui/account/AccountViewModel.kt` |
| `pages/privacy.tsx`                    | none: `Views/PrivacyPolicyLink.swift` opens the web page  | none: `ui/components/PrivacyPolicyLink.kt` opens the web page   |
| `pages/license.tsx`                    | `Views/LicenseView.swift`                                 | `ui/license/LicenseScreen.kt`                                   |
| `pages/how-to-play.tsx`                | `Views/HowToPlayView.swift`                               | `ui/howtoplay/HowToPlayScreen.kt`                               |

Notes on the iOS column:

- `Data/SignIn.swift` holds the `AuthService` protocol, so tests can fake it,
  and `FirebaseAuthService`: the auth state, Sign in with Apple (with its nonce)
  and Google (through the GoogleSignIn package), linking, signing out, deleting
  the account (signing in again, deleting the data, revoking the Apple token and
  deleting the user), and `ensureSignedIn`. `AppAuth.shared` picks the service.
  `Data/Repository.swift` is the protocol the view models use, so tests can swap
  in a fake.
- `Views/AuthModel.swift` is the `@Observable` auth model that `ContentView`
  puts in the environment: the auth state, and the sign-in and sign-out actions
  the screens call. Signing out also clears Firestore's on-disk cache
  (`FirebaseRepository.clearLocalCache`).
- The view models are `HomeViewModel`, `GameViewModel`, `CharacterViewModel` and
  `AccountViewModel` (`Views/AccountViewModel.swift`). The Account screen is
  pushed as `Route.account`.
- There are no separate New Game, New Character or Join Game views. One view
  serves both new and existing (`Route.newGame` and `Route.game`, and the same
  for Characters), and the Join a Game form is part of the Character screen.
  Routes are in `Views/Route.swift`; the `NavigationStack` is in
  `Views/ContentView.swift`.
- There's no equivalent of the web's `RequireSignIn`: screens other than Home
  are only reachable while signed in, and signing out clears the navigation
  stack back to Home.
- Test doubles: `FakeRepository` and `FakeAuthService` in `TrackerheartTests/`
  for the view model tests, and `InMemoryRepository` and `InMemoryAuthService`
  in `Data/` (debug builds only) for the UI tests.

The shared web components map to these iOS files:

| Web (`web/src/components/`) | iOS (`Views/`)                                 |
| --------------------------- | ---------------------------------------------- |
| `Button.tsx`                | `TrackerButtonStyle.swift`                     |
| `ConfirmDialog.tsx`         | `ConfirmButton.swift`                          |
| `Toast.tsx`                 | `StatusMessage.swift`                          |
| `Layout.tsx`, `Wrapper.tsx` | `ScreenContainer.swift`                        |
| `ResourceIcons.tsx`         | `ResourceIconsRow.swift`, `Resource.swift`     |
| `ResourceIconsManager.tsx`  | `ResourceEditor.swift`                         |
| `SignIn.tsx`                | `SignInPanel.swift`, `PrivacyPolicyLink.swift` |

Notes on the Android column:

- Paths are under `android/app/src/main/java/com/trackerheart/`.
  `data/SignIn.kt` holds the `AuthProvider` interface and its Firebase
  implementation (`FirebaseAuthProvider`), so it can be unit tested: the auth
  state `Flow`, Sign in with Google and Apple, linking, signing out,
  reauthenticating, revoking the Apple token, and `ensureSignedIn`. Its `SignIn`
  class builds the flows on top: signing in or linking either provider, the
  conflict messages, and deleting the account. `data/SignInLauncher.kt` holds
  the parts that need an Activity: Credential Manager's Google sheet and the
  Activity Apple's Custom Tab opens from. `data/Repository.kt` is the interface
  the ViewModels use, so tests can swap in a fake; `data/ListenerGroup.kt`
  tracks the snapshot listeners behind each `Flow`.
- The `AppContainer` in `TrackerheartApplication.kt` exposes the auth state as a
  `StateFlow` (`authState`), and its `signOut` and `deleteAccount` also clear
  Firestore's on-disk cache (`FirebaseRepository.clearLocalCache`). The screens
  follow `authState` back to Home when the user signs out.
- The ViewModels are `HomeViewModel`, `GameViewModel`, `CharacterViewModel` and
  `AccountViewModel`, each next to its screen in `ui/home/`, `ui/game/`,
  `ui/character/` and `ui/account/`. The Account screen's route is
  `Route.Account`. They get the repository from the `AppContainer` in
  `TrackerheartApplication.kt` (manual dependency injection, no Hilt).
- As on iOS, there are no separate New Game, New Character or Join Game screens.
  One screen serves both new and existing (`Route.NewGame` and `Route.Game`, and
  the same for Characters), and the Join a Game form is part of the Character
  screen. Routes are in `ui/Route.kt`; the `NavHost` is in
  `ui/TrackerheartNavHost.kt`.
- As on iOS, there's no equivalent of the web's `RequireSignIn`.
- Test doubles: `FakeRepository` and `FakeAuth` in `app/src/test/` for the
  ViewModel tests, and `InMemoryRepository` and `InMemoryAuthProvider` in
  `app/src/debug/` for the instrumented UI tests.

The shared web components map to these Android files:

| Web (`web/src/components/`) | Android (`ui/components/`)                            |
| --------------------------- | ----------------------------------------------------- |
| `Button.tsx`                | `TrackerButton.kt`                                    |
| `ConfirmDialog.tsx`         | `ConfirmDialog.kt` (`ConfirmDialog`, `ConfirmButton`) |
| `Toast.tsx`                 | `StatusMessage.kt`                                    |
| `Layout.tsx`, `Wrapper.tsx` | `TrackerScaffold.kt`                                  |
| `ResourceIcons.tsx`         | `ResourceIconsRow.kt`, `Resource.kt`                  |
| `ResourceIconsManager.tsx`  | `ResourceEditor.kt`                                   |
| `RequiredTag.tsx`           | `NameTextField.kt`                                    |
| `SignIn.tsx`                | `SignInPanel.kt`, `PrivacyPolicyLink.kt`              |

`ui/components/EditorForm.kt` holds the pieces the Game and Character screens
share: the Delete and Save buttons, the "Discard changes?" guard, and the
loading and not-found messages. The brand colors, fonts and Material theme are
in `ui/theme/`.

### Functions the repository must mirror

From `utils/auth.ts`, for signing in (see Sign-in in `docs/requirements.md`):

- `subscribeToAuth`: reports signed out, or signed in with the uid, linked
  providers and email. An anonymous user counts as signed out.
- `signInWithApple`, `signInWithGoogle`: always sign in fresh, replacing any
  anonymous session; never link to an anonymous user. Report a cancel silently,
  and `account-exists-with-different-credential` as the conflict message naming
  the other provider.
- `linkProvider`: link whichever of Apple or Google isn't linked yet to the
  signed-in user.
- `signOut`: sign out of Firebase (and, on iOS and Android, of the provider's
  SDK: `GIDSignIn`, Credential Manager's credential state). On iOS and Android,
  the caller then clears Firestore's on-disk cache with the repository's
  `clearLocalCache`; the web's cache is in memory only.
- `deleteAccount`: Delete Account's steps (see Account in
  `docs/requirements.md`): sign in again with Apple if it's linked, otherwise
  Google; run the `deleteAccountData` it's given; revoke the Apple token if
  Apple is linked; then delete the Firebase Auth user. The web and Android
  revoke Apple's access token from the reauthentication (`revokeAccessToken`);
  iOS revokes with the authorization code from a fresh Sign in with Apple
  (`revokeToken(withAuthorizationCode:)`). On iOS it's `AuthService`'s
  `deleteAccount(deletingData:)`; on Android, `SignIn.deleteAccount`, called by
  `AppContainer.deleteAccount`.
- `ensureSignedIn`: no longer signs in. It waits for the auth state to be known
  and returns the signed-in user's uid, or fails with a not-signed-in error.
  Every read and write waits for it.

From `utils/firestore.ts`. Keep the same write sequences, since the rules check
them:

- `getGamesForCurrentUser`, `getCharactersForCurrentUser`: queries filtered on
  `ownerUid == uid` (the rules require the filter).
- `createGame`: generate a share code, skip it if `ShareCodes/{code}` exists,
  then write `Games/{new id}` and `ShareCodes/{code}` in **one batch**. Retry
  with a new code up to 5 times on permission denied.
- `updateGame`, `updateCharacter`: only the editable fields, plus
  `lastModifiedAt` set to the server timestamp.
- `deleteGame`: one batch that deletes the Game, its ShareCodes entry, and every
  `GameCharacters` mapping where `gameId` and `gmUid` match.
- `createCharacter`: `createdAt` and `lastModifiedAt` are server timestamps.
- `deleteCharacter`: one batch that deletes the Character and its mapping (found
  by query, because deleting a missing mapping is rejected).
- `joinGame`: normalize the code (strip whitespace, uppercase, must match
  `^[0-9A-Z]{6}$`), read `ShareCodes/{code}`, then the Game, then set
  `GameCharacters/{characterId}`.
- `removeCharacterFromGame`: delete `GameCharacters/{characterId}`, used both by
  the player leaving and by the GM removing a Character.
- `deleteAccountData`: the Firestore steps of "Deleting an account" in
  `docs/data-model.md`: delete each of the user's Games with `deleteGame`'s
  batch, then each of their Characters with `deleteCharacter`'s. The Account
  screen calls it after the user signs in again, and only then revokes the Apple
  token and deletes the Firebase Auth user.
- Live listeners: `subscribeToOwnedGame`, `subscribeToOwnedCharacter`,
  `subscribeToGameForCharacter` (follows the mapping, then the Game), and
  `subscribeToCharactersInGame`. The last one follows the mappings and opens
  **one listener per Character**, because the rules only let the GM read
  Characters one document at a time.

## Things to know

- **Identity follows the account.** Users sign in with Google or Apple, and the
  same Google account or Apple ID is the same Firebase user on every platform,
  so someone's Characters appear on the web, iOS and Android alike. A user who
  links both providers has one uid either way. Data made under the old anonymous
  sign-in isn't carried over. Adding another provider later touches all three
  apps and the rules, which accept only `google.com` and `apple.com`.
- **Firebase config files are not secrets.** The web config is already
  committed; committing `GoogleService-Info.plist` and `google-services.json` is
  fine too. Consider Firebase App Check before the store launch.
- **Change the contract everywhere at once.** A schema or rules change must
  update `firebase/firestore.rules` and its tests, `docs/data-model.md`, and
  every app that touches the affected documents.
