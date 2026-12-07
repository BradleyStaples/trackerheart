# Trackerheart iOS app

The native iOS app (Swift + SwiftUI), opened in Xcode. It is one of three
Trackerheart apps in this monorepo; the web app in `../web/` is the reference
implementation.

Before writing code here, read:

- `../AGENTS.md`
- `../docs/requirements.md`: what to build, screen by screen
- `../docs/monorepo-plan.md`: setup and the porting map
- `../docs/data-model.md`: the Firestore contract
- `../docs/ios-tasks.md`: the ordered tasks this app was built from
- `../docs/sign-in-tasks.md`: the setup in Xcode and the consoles for Sign in
  with Apple and Google (S2, S5), and the tasks that added them

Run the unit and UI tests with ⌘U in Xcode. The UI tests launch the app with
`-useInMemoryRepository` (and `-signedOut` to start signed out), so they use the
debug build's `InMemoryRepository` and `InMemoryAuthService`, never Firebase.

@../AGENTS.md
