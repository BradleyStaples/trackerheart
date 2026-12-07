# Trackerheart Android app

The native Android app (Kotlin + Jetpack Compose), opened in Android Studio. It
is one of three Trackerheart apps in this monorepo; the web app in `../web/` is
the reference implementation.

Before writing code here, read:

- `../AGENTS.md`
- `../docs/requirements.md`: what to build, screen by screen
- `../docs/monorepo-plan.md`: setup and the porting map
- `../docs/data-model.md`: the Firestore contract
- `../docs/android-tasks.md`: the ordered tasks this app was built from, and the
  setup steps in Android Studio and the Firebase console
- `../docs/sign-in-tasks.md`: the setup for Sign in with Apple and Google,
  including the signing fingerprints (S4), and the tasks that added them

The Gradle project is in this folder, and the app module in `app/`; sources are
under `app/src/main/java/com/trackerheart/` (see "Porting map" in
`../docs/monorepo-plan.md`). From here, with `JAVA_HOME` set to Android Studio's
bundled JDK:

- `./gradlew test assembleDebug`: the unit tests and a debug build. Run it
  before finishing any change.
- `./gradlew lint`: Android lint, including the accessibility checks.
- `./gradlew connectedDebugAndroidTest`: the Compose UI tests, on a running
  emulator. They use the debug build's `InMemoryRepository` and
  `InMemoryAuthProvider`, never Firebase.

@../AGENTS.md
