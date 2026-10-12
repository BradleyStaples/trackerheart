# iOS app tasks

The tasks for building the iOS app, in order, one per Claude conversation in
Xcode. Project setup (monorepo-plan.md step 4, items 1–3) is done: the Xcode
project is in `ios/TrackerHeart/`, with Firebase configured.

Paths are relative to the repo root.

## How to work through this list

For you:

- Start a new Claude conversation for each task, so each begins with a clear
  context and loads the docs fresh.
- Paste the task's prompt, followed by the standing instruction below.
- After each task: build and run (⌘R), check the "Check" line if there is one,
  read the diff, and commit before starting the next task.

Standing instruction to add to every prompt:

> Follow AGENTS.md and the docs it lists. If anything seems to need a change to
> the Firestore schema or rules, stop and ask me instead. When you finish, tick
> this task's checkbox in docs/ios-tasks.md.

For Claude: work only on the task you're given. Tick its checkbox when it's
complete, and don't start the next task.

## Phase 1: Foundation

- [x] **1. Orient (no code)**

  > Read AGENTS.md, docs/requirements.md, docs/monorepo-plan.md,
  > docs/data-model.md, and web/src/utils/firestore.ts. Summarize how you'll
  > build this app, list the files you plan to create, and ask me anything
  > that's unclear. Don't write code yet. Then mark step 4 in
  > docs/monorepo-plan.md as "in progress", noting that project setup is done.

  Check: the summary mentions a Save button, Fear starting at 0, one listener
  per Character, and iOS 17.

- [x] **2. Project structure and theme**

  > Create the folder groups from the plan (App, Models, Data, Views,
  > Resources). Add the five brand colors from docs/requirements.md to the
  > asset catalog as named colors, working in light and dark appearance, and add
  > a small Theme type for colors and fonts. The fonts are already in
  > ios/TrackerHeart/TrackerHeart/Resources/Fonts/: TikTokSans-Variable.ttf
  > and Geist-Variable.ttf, variable fonts whose named weights include
  > "TikTokSans-SemiBold", "Geist-Regular" and "Geist-Bold". Register both so
  > they're available at launch. The target generates its Info.plist, which
  > can't hold UIAppFonts, so either add an Info.plist file (excluded from the
  > synchronized folder's resources so it isn't copied twice) or register the
  > fonts in code at startup. Use TikTok Sans SemiBold for headings, Geist
  > Regular for body text and Geist Bold for field labels, scaling with Dynamic
  > Type.

  The fonts' licenses (`TikTokSans-OFL.txt`, `Geist-OFL.txt`) sit next to them.
  They're renamed from `OFL.txt` because two files with the same name in the
  app target fail the build.

## Phase 2: Data layer

These tasks must match `docs/data-model.md` exactly. `firebase/firestore.rules`
rejects anything else.

- [x] **3. Models**

  > Port web/src/utils/types.ts to Codable structs in Models/: Game, Character,
  > GameInput, CharacterInput. Use FirebaseFirestore's Codable support for the
  > document ID and server timestamps. Encode only the fields
  > docs/data-model.md lists. Add Swift Testing tests that encoding a new Game
  > and Character produces exactly those fields.

- [x] **4. Share codes**

  > Port createShareCode from web/src/utils/utils.ts to Data/ShareCode.swift,
  > using SecRandomCopyBytes and the same rejection of bytes ≥ 252. Add
  > normalization (strip whitespace, uppercase, validate ^[0-9A-Z]{6}$) and
  > display formatting with spaces. Write tests covering each rule.

- [x] **5. Sign-in**

  > Port ensureSignedIn from web/src/utils/firestore.ts: sign in anonymously
  > once, reuse the uid, and make concurrent callers wait for the same sign-in.
  > Every repository call will await it.

- [x] **6. Repository writes**

  > Create Data/FirebaseRepository.swift with the write and query functions
  > listed under "Functions the repository must mirror" in
  > docs/monorepo-plan.md: getGames/getCharacters for the current user,
  > createGame (one batch with the ShareCodes entry, retried up to 5 times),
  > updateGame, deleteGame, createCharacter, updateCharacter, deleteCharacter,
  > joinGame and removeCharacterFromGame. Follow the write sequences in
  > docs/data-model.md exactly, including server timestamps and batches.

- [x] **7. Repository live updates**

  > Add the four live listeners to FirebaseRepository as AsyncStreams: owned
  > Game, owned Character, the Game for a Character (follow the mapping, then
  > the Game, switching when the mapping changes), and Characters in a Game (one
  > listener per Character, added and removed as mappings change). Treat
  > permission denied as "not found" where web/src/utils/firestore.ts does.
  > Cancelling the stream must remove every listener.

- [x] **8. Try it against Firebase**

  > Add a temporary debug screen, shown in place of ContentView, with buttons
  > that call every repository function in order: create a Game, create a
  > Character, join with the Invite Code, update both, follow the live streams,
  > leave, then delete both. Log each result. Afterwards I'll delete this
  > screen.

  Check: every step succeeds, and the documents appear and disappear in the
  Firebase console. "Permission denied" means the Swift code breaks the
  contract; fix that before building any UI. When it all passes, ask Claude to
  remove the debug screen.

## Phase 3: Building blocks

- [x] **9. Resource icons**

  > Add the 5 SVGs from web/public/icons to the asset catalog with vector data
  > preserved, each split into a fill layer and an outline layer as template
  > images, tinted per state as in "Resource icons" in docs/requirements.md.
  > Build a ResourceIconsRow view: icons with filled, empty and
  > disabled states; wraps after the sixth icon; tapping sets the value. Add a
  > read-only mode with the VoiceOver label "<Label>: <value> of <max>". Build a
  > ResourceEditor around it with a Clear button and an optional Max picker
  > (0–12) that lowers the value when Max drops below it. Include SwiftUI
  > previews of every resource.

- [x] **10. Shared UI**

  > Build the reusable pieces the screens share: primary, secondary and
  > tertiary button styles matching the web app; a confirmation dialog; a
  > short-lived status message for "saved", error and "copied", shown at the
  > top of the screen as described under "Status messages" in
  > docs/requirements.md; and a screen container with the app title and
  > optional subtitle.

## Phase 4: Screens

- [x] **11. Navigation and Home**

  > Set up a NavigationStack with routes for every screen in
  > docs/requirements.md. Build Home: the GM's Games and the player's
  > Characters with their empty-state text, the Add New Game and Add New
  > Character buttons, and the License & Credits link. Reload the lists when
  > returning to Home.

- [x] **12. Game screen**

  > Build the New Game / Game screen from docs/requirements.md, with an
  > @Observable view model. Include the form, the Invite Code with spaces and a
  > Copy button, the Fear editor (a new Game starts at 0), and Home/Delete/Save
  > with the exact messages. Saving a new Game opens its screen showing "Game
  > saved." Edits apply only on Save. Below the form, list Characters in the
  > Game, updating live, each with Remove from Game.

- [x] **13. Character screen**

  > Build the New Character / Character screen from docs/requirements.md.
  > Include the form, Hope and the three Max-limited resources, and
  > Home/Delete/Save with the same save rule as the Game screen. If the
  > Character is in a Game, show the "This character is part of…" line, live
  > read-only Fear, and Leave Game. If not, and the Character is saved, show
  > the Join a Game form with its two error messages, switching to the Game as
  > soon as the join succeeds.

- [x] **14. License & Credits**

  > Build the License & Credits screen from docs/requirements.md, with the
  > Daggerheart banner and logo from web/public, the license text with working
  > links, and the MIT License.

- [x] **15. App icon**

  > Create the app icon from docs/trackerheart_logo.webp, as described under
  > "App icons" in docs/requirements.md: convert to PNG, flatten onto white at
  > 1024×1024, and add it to the app icon set.

## Phase 5: Polish and hardening

- [x] **16. Edge cases**

  > Handle what happens when data changes underneath a screen. The GM deletes
  > the Game while a player is viewing it. The GM removes a Character the
  > player is viewing. The Game or Character is opened from a stale list after
  > being deleted. A save fails offline. Make each case show something sensible
  > instead of hanging or crashing, and show loading states while data first
  > arrives.

- [ ] **17. Accessibility and layout**

  > Check every screen with Dynamic Type at the largest sizes, VoiceOver, dark
  > mode, landscape, and iPad. Fix anything clipped, unlabeled or unreachable.
  > Add the gold-light, teal-light and blue-dark colors from the Visual design
  > table in docs/requirements.md to the asset catalog and Theme, and use them
  > for small text as the table says.

- [ ] **18. Tests**

  > Add Swift Testing tests for the view models (save, delete, join, and their
  > error paths) using a fake repository, and one UI test for create Character
  > → Save → back to Home. Make sure the full test suite passes.

## Phase 6: Cross-check and docs

- [ ] **19. Test with the web app**

  > Help me run the end-to-end check from docs/monorepo-plan.md: create a Game
  > on the web, join it from iOS with the Invite Code, change Fear on the web
  > and confirm it appears on iOS after saving, then change HP on iOS and
  > confirm the GM's web page updates.

- [ ] **20. Update the docs**

  > Update docs/monorepo-plan.md: mark step 4 done, and correct the porting map
  > to the file names you actually used. If anything in docs/requirements.md
  > turned out to be ambiguous, list it for me rather than changing it.

## Later, before the App Store

Not tasks for Claude yet; run them when you're ready to ship:

- **Privacy:** App Store privacy labels, and checking that the Firebase privacy
  manifests are included.
- **App Check:** turn on Firebase App Check, as the plan suggests.
- **Release:** set version and build numbers, then do a TestFlight build.
