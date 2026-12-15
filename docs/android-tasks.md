# Android app tasks

How to build the Android app: first the setup you do by hand in Android Studio
and the Firebase console, then the build tasks, in order, one per Claude
conversation. It follows the same approach as `docs/ios-tasks.md`, which built
the iOS app.

Paths are relative to the repo root.

## Part 1: Setup (for you, not Claude)

Do these once, in order. Claude can't click through Android Studio wizards or
the Firebase console. Once Claude Code is running (step S4), you can ask it
anything about these steps.

### S1. Install the tools

1. Install the latest stable **Android Studio** from
   https://developer.android.com/studio. On first launch, let the setup wizard
   install the default Android SDK, platform tools and emulator.
2. Make the bundled JDK available to the command line, so you and Claude can run
   `./gradlew` from a terminal. Add this to `~/.zshrc`, then open a new
   terminal:

   ```sh
   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
   ```

3. Create an emulator: **Tools › Device Manager › +** (Create Virtual Device),
   pick a phone such as **Pixel 9**, and choose the newest system image marked
   **Google Play**. Firebase works best with Google Play services on the device.
   To use a real phone instead, turn on Developer options and USB (or wireless)
   debugging on it.

### S2. Create the project

The Android Studio project lives directly in `android/`: `android/` holds
`settings.gradle.kts` and `gradlew`, and the app module is `android/app/`. This
differs from iOS, where Xcode added a `Trackerheart/` folder inside `ios/`.

1. **File › New › New Project…**, then **Phone and Tablet › Empty Activity**
   (the Jetpack Compose template). Next.
2. Fill in:

   | Field                        | Value                                      |
   | ---------------------------- | ------------------------------------------ |
   | Name                         | `Trackerheart`                             |
   | Package name                 | `com.trackerheart`                         |
   | Save location                | `/Users/bradley/code/trackerheart/android` |
   | Minimum SDK                  | API 26 ("Oreo"; Android 8.0)               |
   | Build configuration language | Kotlin DSL (build.gradle.kts)              |

   Check that Save location ends in `/android` and not `/android/Trackerheart`;
   Android Studio sometimes appends the project name when you edit the Name
   after the location. API 26 is the lowest level where Compose can select a
   weight from the variable fonts the app uses.

3. Android Studio warns that the folder isn't empty, because it already holds
   `AGENTS.md` and `CLAUDE.md`. Continue anyway.
4. Wait for the first Gradle sync to finish, then press **Run ▶** (⌃R) with your
   emulator selected. You should see "Hello Android!".
5. Commit. The repo's root `.gitignore` already ignores `.gradle/`, `build/`,
   `local.properties` and `.idea/`; check `git status` doesn't list any of them.
   Keep the template versions of Kotlin, AGP and Compose; don't upgrade or
   downgrade them now.

### S3. Register the app with Firebase

1. Open the [Firebase console](https://console.firebase.google.com), project
   **trackerheart-ed2ae**, then **Project settings › General › Your apps › Add
   app › Android**.
2. Android package name: `com.trackerheart`. App nickname:
   `Trackerheart Android`. Leave the SHA-1 blank for now; Google and Apple
   sign-in need it, and S4 in `docs/sign-in-tasks.md` adds it.
3. Download `google-services.json` and put it in `android/app/` (next to
   `app/build.gradle.kts`, not in `src/`).
4. Skip the console's "Add Firebase SDK" step; task 2 does it. Click through to
   the end.
5. **Authentication › Sign-in method**: no change needed. The app was first
   built with Anonymous sign-in, since replaced by Apple and Google (see
   `docs/sign-in-tasks.md`). Leave **Anonymous** off once the rollout has turned
   it off (R2 in `docs/rollout.md`).
6. Commit `google-services.json`. Firebase config files aren't secrets (see
   `docs/monorepo-plan.md`).

### S4. Set up Claude Code in Android Studio

Claude Code runs in Android Studio through Anthropic's JetBrains plugin. Android
Studio is a supported IDE ([docs](https://code.claude.com/docs/en/jetbrains)).

1. Install the Claude Code CLI if you don't have it already (`claude --version`
   to check). Follow https://code.claude.com/docs/en/setup.
2. In Android Studio, **Settings › Plugins › Marketplace**, search for **Claude
   Code**, and install **Claude Code [Beta]** by Anthropic. Quit and reopen
   Android Studio. Restarting from the plugin dialog isn't always enough.
3. Open the built-in terminal (**View › Tool Windows › Terminal**). It opens in
   `android/`. Start Claude with access to the rest of the repo:

   ```sh
   claude --add-dir ..
   ```

   Claude loads `android/CLAUDE.md`, which pulls in `android/AGENTS.md` and the
   root `AGENTS.md`. `--add-dir ..` lets it read `docs/`, `web/` (the reference
   implementation), `ios/` and `firebase/` without asking each time. If you
   start Claude another way, such as ⌘Esc, run `/add-dir ..` in the session.

4. Run `/ide` and check that it says it's connected to Android Studio. Diffs
   then open in Android Studio's diff viewer, and Claude sees the file and lines
   you have selected.
5. Sign in with your Claude account when asked.

Android Studio also has its own AI agent, which can use Claude through an
Anthropic API key (Settings › Tools › AI › Model Providers in recent versions).
These tasks assume Claude Code, because it loads `CLAUDE.md`, runs Gradle and
tests itself, and works the same way across the whole repo.

## Part 2: Build tasks

### How to work through this list

For you:

- Start a new Claude conversation for each task (`/clear`, or quit and rerun
  `claude --add-dir ..`), so each begins with a clear context and loads the docs
  fresh.
- Paste the task's prompt, followed by the standing instruction below.
- After each task, run the app (▶) and check the "Check" line if there is one.
  Read the diff, then commit before starting the next task.

Standing instruction to add to every prompt:

> Follow AGENTS.md and the docs it lists. If anything seems to need a change to
> the Firestore schema or rules, stop and ask me instead. Before you finish, run
> `./gradlew test assembleDebug` from android/ and fix any failures. When you
> finish, tick this task's checkbox in docs/android-tasks.md.

For Claude: work only on the task you're given. Tick its checkbox when it's
complete, and don't start the next task. The iOS app (`ios/Trackerheart/`) is
already finished and was built from the same docs. Read it when the docs leave
something open, but write idiomatic Kotlin and Compose rather than translating
Swift. Where the iOS app and the web app disagree, the web app and the docs win;
mention the difference.

### Phase 1: Foundation

- [x] **1. Orient (no code)**

  > Read AGENTS.md, docs/requirements.md, docs/monorepo-plan.md,
  > docs/data-model.md, web/src/utils/firestore.ts, and skim the iOS app in
  > ios/Trackerheart/Trackerheart/ (especially Data/ and Views/). Look at the
  > Android project the template created in android/. Summarize how you'll build
  > this app, list the packages and files you plan to create under
  > com.trackerheart (model/, data/, ui/), and ask me anything that's unclear.
  > Don't write code yet. Then mark step 3 in docs/monorepo-plan.md as "in
  > progress", noting that project setup and Firebase registration are done.

  Check: the summary mentions a Save button, Fear starting at 0, one listener
  per Character, minSdk 26, ViewModels with `StateFlow`, Navigation Compose, and
  a `Repository` interface so tests can use a fake.

- [x] **2. Firebase and app configuration**

  > Add to the version catalog (gradle/libs.versions.toml) and the build files:
  > the com.google.gms.google-services plugin; the Firebase BoM with
  > firebase-auth and firebase-firestore (the main modules; the -ktx modules no
  > longer exist); kotlinx-coroutines-play-services for await(); Navigation
  > Compose with type-safe routes (and the Kotlin serialization plugin it
  > needs); lifecycle-viewmodel-compose and lifecycle-runtime-compose. For
  > tests, add kotlinx-coroutines-test and Turbine. In the manifest, lock the
  > activity to portrait as docs/requirements.md describes under "Mobile
  > layout". Add an Application subclass holding a small AppContainer for manual
  > dependency injection (no Hilt), so tests can swap the repository later.
  > Confirm Firebase initializes at launch with no errors in Logcat.

  Check: the app still runs, and Logcat (filter "Firebase") shows no errors.

- [x] **3. Theme and fonts**

  > Create ui/theme/ with the eight brand colors from docs/requirements.md
  > ("Visual design"), a Material 3 color scheme that keeps the brand colors in
  > both light and dark system appearance (as the iOS asset catalog does), and
  > light status and navigation bar icons on the purple background with
  > edge-to-edge enabled. Copy the fonts from
  > ios/Trackerheart/Trackerheart/Resources/Fonts/ into
  > android/app/src/main/res/font/, renamed to valid resource names
  > (tiktoksans_variable.ttf, geist_variable.ttf). They're variable fonts, so
  > select weights with FontVariation.Settings. Put their OFL license files
  > under app/src/main/assets/licenses/, since res/font accepts only fonts.
  > Build a Typography with TikTok Sans SemiBold for headings, Geist Regular for
  > body text and Geist Bold for field labels, all in sp so they follow the
  > system font size. Replace the template's "Hello Android!" with a sample
  > screen that shows each text style and color, with a @Preview.

  Check: the preview and the emulator show TikTok Sans headings and Geist body
  text on purple, in both light and dark mode (Settings › Display › Dark theme).

### Phase 2: Data layer

These tasks must match `docs/data-model.md` exactly. `firebase/firestore.rules`
rejects anything else.

- [x] **4. Models**

  > Port web/src/utils/types.ts to Kotlin data classes in model/: Game,
  > Character, GameInput and CharacterInput. Read documents from a
  > DocumentSnapshot by hand rather than with toObject(): Firestore returns
  > integers as Long, so convert them to Int, and a document with a pending
  > server timestamp has null createdAt/lastModifiedAt in local snapshots, so
  > make those nullable. Build the maps written on create and update in plain
  > functions, using FieldValue.serverTimestamp() for timestamps, so writes
  > contain exactly the fields docs/data-model.md lists. Add JUnit tests that
  > the create and update maps for a Game, a Character and a ShareCodes entry
  > contain exactly those fields, with integers as Int and never Double.

- [x] **5. Share codes**

  > Port createShareCode from web/src/utils/utils.ts to data/ShareCode.kt, using
  > java.security.SecureRandom and the same rejection of bytes ≥ 252. Add
  > normalize (strip all whitespace, uppercase, return null unless it matches
  > ^[0-9A-Z]{6}$) and display formatting with spaces ("A B C 1 2 3"). Write
  > JUnit tests covering each rule, including that every character appears and
  > none outside the alphabet do.

- [x] **6. Sign-in**

  > Port ensureSignedIn from web/src/utils/firestore.ts to data/SignIn.kt: wait
  > for Firebase Auth to restore any saved user, sign in anonymously only if
  > there isn't one, reuse the uid, and make concurrent callers share one
  > sign-in (for example a Mutex-guarded Deferred). If sign-in fails, the next
  > call tries again. Every repository call will await it. Put Firebase Auth
  > behind a small interface so this can be unit tested, and test the sharing
  > and the retry.

- [x] **7. Repository writes**

  > Create data/Repository.kt, the interface the ViewModels will use, and
  > data/FirebaseRepository.kt with the write and query functions listed under
  > "Functions the repository must mirror" in docs/monorepo-plan.md:
  > getGames/getCharacters for the current user, createGame (one batch with the
  > ShareCodes entry, retried up to 5 times), updateGame, deleteGame,
  > createCharacter, updateCharacter, deleteCharacter, joinGame and
  > removeCharacterFromGame. Make them suspend functions, and follow the write
  > sequences in docs/data-model.md exactly, including server timestamps and
  > batches. Detect permission denied with
  > FirebaseFirestoreException.Code.PERMISSION_DENIED. Offline, Firestore
  > applies a write to its cache at once but its Task doesn't complete until the
  > device reconnects, so a save would spin forever: as
  > ios/Trackerheart/Trackerheart/Data/FirebaseRepository.swift does, give up
  > waiting after 10 seconds with a distinct exception, letting the queued write
  > carry on. Log each failure with Log.e, as the web app logs with
  > console.error.

- [x] **8. Repository live updates**

  > Add the four live listeners to Repository and FirebaseRepository as Flows
  > built with callbackFlow: owned Game, owned Character, the Game for a
  > Character (follow the mapping, then the Game, switching when the mapping
  > changes), and Characters in a Game (one listener per Character, added and
  > removed as mappings change, reporting only once every Character has loaded,
  > sorted by ID as the web app does). Treat permission denied as "not found"
  > where web/src/utils/firestore.ts does, and wait for sign-in before
  > listening. Cancelling the collector must remove every listener (awaitClose).

- [x] **9. Try it against Firebase**

  > Add a temporary debug screen, shown in place of the sample screen, with
  > buttons that call every repository function in order: create a Game, create
  > a Character, join with the Invite Code, update both, follow the live Flows,
  > leave, then delete both. Log each result to Logcat with the tag "RepoDebug"
  > and show it on screen. Afterwards I'll delete this screen.

  Check: every step succeeds, and the documents appear and disappear in the
  Firebase console (Firestore Database › Data). "Permission denied" means the
  Kotlin code breaks the contract; fix that before building any UI. When it all
  passes, ask Claude to remove the debug screen and commit.

### Phase 3: Building blocks

- [x] **10. Resource icons**

  > Convert the 6 SVGs in web/public/icons/ to Android vector drawables in
  > res/drawable/, converting the path data rather than redrawing. A drawable
  > can only be tinted one color, so split each icon into a fill layer and an
  > outline layer (icon_heart_fill.xml, icon_heart_outline.xml and so on), as
  > the iOS asset catalog does in
  > ios/Trackerheart/Trackerheart/Resources/Assets.xcassets/ResourceIcons/. Tint
  > each layer per state as in "Resource icons" in docs/requirements.md. Build
  > ui/components/ResourceIconsRow.kt: an editable mode that starts with the 0
  > icon, lays out 0–6 on the first row and 7–12 on the second, lined up under
  > 1–6, with filled, empty and disabled states, where tapping sets the value;
  > and a read-only mode with no 0 icon, wrapping after the sixth icon, whose
  > TalkBack text is "<Label>: <value> of <max>" as one merged node. For
  > editable icons, the content description is the number, the click label and a
  > long-press Material 3 tooltip say the value it sets ("2 Hit Points", "0 Hit
  > Points"), and disabled icons have neither. Size icons from the available
  > width so seven fit on a 360dp-wide phone with 16dp padding, keeping touch
  > targets as close to 48dp as the width allows. Build ResourceEditor around
  > it: the resource's name with an optional Max dropdown (0–12) at the far end
  > of the same row, which lowers the value when Max drops below it. Add
  > @Previews of every resource in each state.

- [x] **11. Shared UI**

  > Build the reusable pieces the screens share in ui/components/, following the
  > porting table for shared components in docs/monorepo-plan.md (use the web
  > components and their iOS counterparts as reference): primary, secondary and
  > tertiary buttons matching the web app; a name text field that cuts input to
  > 100 characters (MAX_NAME_LENGTH) and marks it required; a confirmation
  > dialog built on AlertDialog, where dismissing counts as cancel; status
  > messages as a Material 3 Snackbar with SnackbarDuration.Short,
  > withDismissAction = true, and blue or red colors by tone (carry the tone in
  > custom SnackbarVisuals), as described under "Status messages" in
  > docs/requirements.md; and a screen scaffold with a TopAppBar showing the
  > "Trackerheart" title and an optional Up arrow, the SnackbarHost, a scrolling
  > full-width column with 16dp horizontal padding inside the system bar insets,
  > and the "License & Credits" link at the end. Add @Previews.

### Phase 4: Screens

- [x] **12. Navigation and Home**

  > Set up Navigation Compose with type-safe routes for every screen in
  > docs/requirements.md: Home, NewGame, Game(id), NewCharacter, Character(id)
  > and License. Back and the Up arrow return to the previous screen, and Home
  > has no Up arrow. Build HomeScreen with a HomeViewModel exposing a StateFlow:
  > the GM's Games and the player's Characters, each list showing "Loading..."
  > until its first fetch finishes, then its items or its empty-state text (also
  > shown if the fetch fails); the Add New Game and Add New Character buttons;
  > and the License & Credits link. Reload the lists each time Home becomes
  > visible again. Add a placeholder for each other screen so every route can be
  > reached.

- [x] **13. Game screen**

  > Build the New Game / Game screen from docs/requirements.md, with a
  > GameViewModel (the Game ID from SavedStateHandle; null for a new Game).
  > Include the form, the Invite Code with spaces and a Copy button (Compose
  > clipboard, copying without spaces), the Fear editor (a new Game starts at
  > 0), and Delete/Save with the exact messages and layout. Port the draft logic
  > from web/src/hooks/useDraft.ts: edits stay local until Save; Save is
  > disabled until the trimmed form differs from the saved Game and while
  > saving; and when the saved Game changes, the form follows it unless it has
  > unsaved edits. Saving a new Game navigates to its Game screen, replacing New
  > Game in the back stack (popUpTo inclusive), and shows "Game saved." there.
  > Deleting returns Home, removing the Game from the back stack. With unsaved
  > edits, leaving by Back (BackHandler), the Up arrow or the License link asks
  > "Discard changes?" with Discard and Keep Editing. Keep the draft in the
  > ViewModel so it survives configuration changes such as switching to dark
  > mode. Below the form, list "Characters in game: <count>" with each
  > Character's name, player name and read-only resources updating live, each
  > with Remove from Game and its confirmation.

- [x] **14. Character screen**

  > Build the New Character / Character screen from docs/requirements.md, with a
  > CharacterViewModel, reusing the patterns from the Game screen. Include the
  > form, Hope and the three Max-limited resources, and Delete/Save with the
  > same draft, save, delete and discard rules. If the Character is in a Game,
  > show "This character is part of <game> by <GM name>", the GM's Fear
  > read-only and updating live, and Leave Game with its confirmation. If not,
  > and the Character is saved, show the Join a Game form: an Invite Code field
  > (uppercase keyboard, no autocorrect, Done submits), Join Game disabled until
  > ShareCode.normalize accepts the field, and the two error messages, switching
  > to the Game as soon as the join succeeds.

- [x] **15. License & Credits**

  > Build the License & Credits screen from docs/requirements.md. Copy
  > web/public/daggerheart-compatible-logo.webp and
  > web/public/daggerheart-logo-small.png into res/drawable/ with valid resource
  > names, and give both images content descriptions. Include the license text
  > with working links (AnnotatedString with LinkAnnotation.Url) and the MIT
  > License from LICENSE. This screen has no License & Credits link of its own.

- [x] **16. App icon**

  > Create the adaptive app icon from docs/trackerheart_logo.webp, as described
  > under "App icons" in docs/requirements.md. Convert it to PNG with sips, then
  > generate the foreground layer at each density, scaled so the whole heart
  > fits inside the 66dp safe zone of the 108dp canvas; a solid white background
  > layer; and a monochrome layer made from the logo's silhouette (its alpha
  > channel) for themed icons. Write mipmap-anydpi-v26/ic_launcher.xml and
  > ic_launcher_round.xml, and remove the template's default icon files. If you
  > can't generate the images with the tools available, give me exact steps for
  > Android Studio's Image Asset Studio (File › New › Image Asset) instead.

  Check: the launcher shows the heart uncropped in circle and squircle masks
  (long-press the home screen › Wallpaper & style › Icon shape on Pixel images),
  and with themed icons turned on.

### Phase 5: Polish and hardening

- [x] **17. Edge cases**

  > Handle what happens when data changes underneath a screen. The GM deletes
  > the Game while a player is viewing it. The GM removes a Character the player
  > is viewing. The Game or Character is opened from a stale list after being
  > deleted. A save fails or times out offline (airplane mode). The app is
  > killed in the background and restored on a Game or Character screen. Make
  > each case show something sensible instead of hanging or crashing, show
  > loading states while data first arrives, and compare with how the iOS app
  > handles each case.

- [x] **18. Accessibility and layout**

  > Check every screen with TalkBack, font size and display size at their
  > largest, dark theme, and a small 360dp-wide phone emulator. Fix anything
  > clipped, unlabeled, unreachable or out of order. Check text contrast against
  > the table in docs/requirements.md, and touch targets of at least 48dp where
  > the layout allows. Run ./gradlew lint and fix the accessibility and
  > correctness warnings. Tell me what to check by hand with the Accessibility
  > Scanner app.

- [x] **19. Tests**

  > Add JUnit tests for the ViewModels (save, delete, join, leave, the Save
  > button's enabled state, the draft following saved changes, and the error
  > paths) using a FakeRepository, kotlinx-coroutines-test and Turbine. Add an
  > InMemoryRepository, in the debug source set only, that the AppContainer uses
  > when instrumented tests run, so no test talks to the real Firebase project
  > (as the iOS UI tests do with -useInMemoryRepository). Then add two Compose
  > UI tests in androidTest: create Character → Save → back to Home, and create
  > Game → Save → back to Home, each checking the new item is listed. Make sure
  > ./gradlew test and ./gradlew connectedDebugAndroidTest (with the emulator
  > running) both pass.

### Phase 6: Cross-check and docs

- [x] **20. Test with the web and iOS apps**

  > Help me run an end-to-end check across all three apps: create a Game on the
  > web, join it from Android with the Invite Code, change Fear on the web and
  > confirm it appears on Android after saving, then change HP on Android and
  > confirm the GM's web page updates. Then do the same with the GM on Android
  > and a player on iOS. Watch Logcat for Firestore errors throughout.

- [x] **21. Update the docs**

  > Update docs/monorepo-plan.md: mark step 3 done with a short status like step
  > 4's (project location, package, how to run tests), and correct the porting
  > map's Android column to the file names you actually used, adding Android
  > notes and a shared-components table like the iOS ones. Update
  > android/AGENTS.md if anything in it is out of date. If anything in
  > docs/requirements.md turned out to be ambiguous, or the Android app differs
  > from the web or iOS app, list it for me rather than changing it.

## Later, before the Play Store

Not tasks for Claude yet; run them when you're ready to ship:

- **Phones only:** exclude tablets in the Play Console device catalog, as
  `docs/requirements.md` says under "Mobile layout".
- **Data safety:** fill in the Play Console Data safety form (Firebase Auth and
  Firestore collect an app-scoped identifier and user content).
- **App Check:** turn on Firebase App Check with the Play Integrity provider, as
  the plan suggests, for all three apps together.
- **Release:** set up Play App Signing and an upload key, set `versionCode` and
  `versionName`, turn on R8 for release builds and check that the app still
  works, then publish to an internal testing track.
