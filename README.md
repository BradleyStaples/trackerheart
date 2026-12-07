# Trackerheart

Trackerheart is a real-time resource tracker for
[Daggerheart](https://www.daggerheart.com), the tabletop role-playing game. The
Game Master (GM) and every player at the table see the same numbers, and the
numbers update for everyone as soon as anyone saves a change.

It runs on the web, iPhone and Android, and all three share one account and the
same data.

## What it does

The Home screen lists your Games and your Characters, depending on whether you
GM, play, or do both.

### For Game Masters

- Create a Game with a name and GM name. Fear starts at 0; set it to the number
  of players once the table is ready.
- Each Game gets a unique 6-character Invite Code for players to join with. A
  button copies it.
- On the Game screen, set and save the GM's **Fear** (0–12), and see every
  joined Character's Hope, Hit Points, Stress and Armor Slots update as their
  players save them.
- Remove a Character from the Game.

### For Players

- Create a Character with a name, player name, and a max for Hit Points, Stress
  and Armor Slots.
- On the Character screen, mark and clear **Hit Points**, **Stress** and **Armor
  Slots**, and set **Hope** (0–6).
- Join a Game by entering the GM's Invite Code, then see the GM's Fear on the
  Character screen.
- Leave a Game at any time.

### Accounts

Sign in with Apple or Google. There's no separate sign-up: your first sign-in
creates your account. Your Games and Characters belong to that account, so they
appear wherever you sign in with it, on the web, iPhone or Android.

From the Account screen you can link the other provider so either one signs in
to the same account, sign out, or delete your account along with all your Games
and Characters. The [Privacy Policy](web/src/pages/privacy.tsx) is at
`https://trackerheart.com/privacy`.

## Repository layout

| Folder      | What it is                                                   | Open with      |
| ----------- | ------------------------------------------------------------ | -------------- |
| `web/`      | Next.js web app (TypeScript, React, Tailwind)                | VS Code        |
| `ios/`      | Native iOS app (Swift, SwiftUI)                              | Xcode          |
| `android/`  | Native Android app (Kotlin, Jetpack Compose)                 | Android Studio |
| `firebase/` | Firestore security rules and their tests, shared by all apps | VS Code        |
| `docs/`     | Requirements, the Firestore data model and the repo plan     |                |

The apps share no code. They stay compatible by following the same Firestore
contract, which the security rules enforce. Start with:

- [`docs/requirements.md`](docs/requirements.md): what the apps do, screen by
  screen.
- [`docs/data-model.md`](docs/data-model.md): the Firestore collections, fields
  and write sequences every app must follow.
- [`docs/monorepo-plan.md`](docs/monorepo-plan.md): how each app is set up, and
  which file in each native app ports which web file.

### Web

Uses the Node version in `web/.nvmrc`.

```sh
cd web
nvm use
npm install
npm run dev    # local development server
npm test       # unit, page and accessibility tests
npm run lint
```

### iOS

Open `ios/Trackerheart/Trackerheart.xcodeproj` in Xcode. The app targets iPhone,
iOS 17.6 or later. Run the tests with ⌘U; the UI tests use an in-memory
repository, never Firebase.

### Android

Open `android/` in Android Studio. From the command line, with `JAVA_HOME` set
to Android Studio's bundled JDK:

```sh
cd android
./gradlew test assembleDebug       # unit tests and a debug build
./gradlew connectedDebugAndroidTest  # UI tests, on a running emulator
```

Google and Apple sign-in need the build's signing fingerprints registered in
Firebase (S4 in [`docs/sign-in-tasks.md`](docs/sign-in-tasks.md)).

### Firebase

The Firestore rules, and the tests every app relies on, live in `firebase/`. The
tests run against the Firestore emulator, which needs Java 21 or later.

```sh
cd firebase
npm install
npm test              # rules tests against the emulator
npm run deploy:rules  # deploy firestore.rules to production
```

## License

The code is released under the [MIT License](LICENSE).

Trackerheart is an independent product published under the Darrington Press
Community Gaming License. It includes material from the Daggerheart System
Reference Document 1.0, © Critical Role, LLC. See the in-app
[License & Credits](web/src/pages/license.tsx) page for details.
