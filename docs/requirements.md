# Trackerheart requirements

What Trackerheart does and how it should behave, for whoever builds any of its
apps: web (`web/`), iOS (`ios/`) or Android (`android/`). Two companion docs
cover the rest:

- `docs/monorepo-plan.md`: how the repo is laid out, how each app is set up, and
  which web files each native file ports.
- `docs/data-model.md`: the Firestore contract every app must follow exactly.

The web app is the reference implementation.

## Role

You're a senior developer on the platform you're working in:

| App     | Language and UI                 | Conventions                                                                               |
| ------- | ------------------------------- | ----------------------------------------------------------------------------------------- |
| Web     | TypeScript, React, Tailwind CSS | Functional components with hooks; TypeScript interfaces for all props; minimal custom CSS |
| iOS     | Swift, SwiftUI (iOS 17+)        | `@Observable` view models, `NavigationStack`, async/await, Swift concurrency              |
| Android | Kotlin, Jetpack Compose         | ViewModels with `StateFlow`, Navigation Compose, coroutines and `Flow`                    |

Write idiomatic code for that platform rather than translating the web app line
by line. Match the web app's behavior, not its structure.

## Background

Trackerheart tracks resources for [Daggerheart](https://www.daggerheart.com), a
tabletop role-playing game. A table has one Game Master (GM) and several
players, each playing a Character. Everyone sees the same numbers, and saved
changes appear for everyone right away.

- The **GM** creates and edits Games. A Game has a resource called **Fear**, an
  integer from 0 to 12. A new Game starts at 0 Fear. In Daggerheart, the GM
  starts with Fear equal to the number of players, which isn't known when the
  Game is created, so the GM sets it once the table is ready.
- Each Game has a unique 6-character **Invite Code** (called the share code in
  code and data) that players use to join it.
- **Players** create and edit Characters. A Character has four resources:
  - **Hope**: 0 to 6.
  - **Hit Points**, **Stress** and **Armor Slots**: each has a Max (0 to 12) and
    a number of marked slots (0 to its Max).
- A Character plays in at most one Game at a time.
- **Changes are saved with a Save button.** Edits to a Game or Character,
  including tapping resource icons, stay on that screen until the user presses
  Save. Once saved, everyone viewing that Game or Character sees the change
  right away without refreshing.
- The same person can be a GM, a player, or both.

## All apps

- **Backend:** Google Cloud Firestore with real-time listeners, using the
  Firebase SDK for the platform. All three apps share one Firebase project
  (`trackerheart-ed2ae`) and must follow `docs/data-model.md` exactly.
- **Sign-in:** every user signs in with **Sign in with Apple** or **Sign in with
  Google**, through Firebase Authentication. There is no anonymous use and no
  email-and-password sign-in.
  - **Both providers in every app.** Wherever the app offers sign-in, it shows
    "Sign in with Apple" first and "Sign in with Google" second, both the same
    size, each in its provider's official button style. A Google account or an
    Apple ID is the same user on the web, iOS and Android, so it sees the same
    Games and Characters everywhere.
  - **What a user owns belongs to their account,** not to a browser or app
    install. There is no separate sign-up: the first sign-in creates the
    account. Names are still typed into each Game and Character; the account's
    name is never shown or stored in Firestore.
  - **Old anonymous sessions count as signed out.** A browser or install that
    still holds an anonymous Firebase session from an earlier version shows the
    signed-out state. Signing in replaces that session; the app never links an
    anonymous user to Google or Apple, so nothing made anonymously carries over.
  - **Cancelling** the provider's popup, sheet or browser tab shows nothing. Any
    other sign-in failure shows "Unable to sign in, please try again."
  - **One account per email address.** Firebase refuses to create a second
    account for an email address that already signed in with the other provider.
    The app then shows "This email is already used with <other
    provider>. Sign in with <other provider>, then link <this provider> from
    your Account." For example, trying Google with an email already used with
    Apple shows "This email is already used with Apple. Sign in with Apple, then
    link Google from your Account." Since there are only two providers, the
    other provider is always the one the user didn't just try.
  - **Linking:** the Account screen offers to link whichever provider isn't
    linked yet, after which the user can sign in either way. Apple's "Hide My
    Email" relay addresses never match a Google address, so those users never
    see the conflict above and link by hand if they want to.
  - **Linking an account that's already in use.** If the provider being linked
    has already signed in by itself, it has its own Firebase user, with its own
    Games and Characters, and linking fails. This happens only when the two
    emails differ, such as with "Hide My Email". The apps don't merge the two
    accounts: the rules never let a document's owner change. Instead the app
    shows "That <provider> account already has its own Trackerheart account. To
    link it here, sign in with <provider> and delete that account first." The
    user signs out, signs in with that provider, deletes that account from its
    Account screen, then signs back in and links again. Firebase reports this as
    "credential already in use" or "email already in use", and both get this
    message:
    - **Web:** `auth/credential-already-in-use` or `auth/email-already-in-use`.
    - **iOS:** `AuthErrorCode.credentialAlreadyInUse` or `.emailAlreadyInUse`.
    - **Android:** `FirebaseAuthUserCollisionException` with error code
      `ERROR_CREDENTIAL_ALREADY_IN_USE` or `ERROR_EMAIL_ALREADY_IN_USE`.
  - **Signing out** from the Account screen returns Home, signed out. On the
    web, signing out in one tab signs out every tab of that browser. On iOS and
    Android, it also clears the navigation stack back to Home, and clears
    Firestore's on-disk cache, so the next user on the device can't read the
    last user's documents from it (the web's cache is in memory only).
  - **Deleting an account** from the Account screen deletes every Game and
    Character the user owns and then the account itself (see Account and
    `docs/data-model.md`). App Store and Google Play rules require deletion in
    the app, and Google Play also requires a web link for it, which the web
    app's `/account` page serves.
- **Layout:** web is fully responsive and works on phones and larger screens.
  Native apps are phone-sized and portrait only (see Mobile layout), and support
  both light and dark system appearance, keeping the brand colors in both.
- **Accessibility:** every control has an accessible label. Read-only resource
  displays announce their value, for example "Fear: 5 of 12". Text meets the
  contrast ratios under Visual design.

## Screens

Names below are the screen names used in the porting map in
`docs/monorepo-plan.md`.

Every screen except License & Credits ends with a "License & Credits" link to
that screen. The same footer also links to How To Play, to the right of License
& Credits and separated from it by a pipe (`|`). Each footer leaves out the link
to the screen it's on. On Home, while signed in, the footer starts with an
**"Account"** link to the Account screen, to the left of License & Credits and
separated from it by another pipe. Where the links stack, as at the iOS app's
accessibility text sizes, Account is the first, at the top.

Every screen except Home has a **Back** arrow at the leading edge of the header
that returns to the previous screen:

- **Web:** a circular button with a left chevron, to the left of the
  "Trackerheart" title. It goes back in the browser's history when the previous
  page is part of the app, and otherwise goes Home, so it never leaves the site.
- **iOS:** the navigation bar's system Back button.
- **Android:** the top app bar's navigation (Up) icon. The system Back gesture
  does the same.

### Signed out

Home, License & Credits, How To Play and the web's Privacy Policy page work
while signed out. Every other screen (New Game, Game, New Character, Character
and Account) needs a signed-in user:

- **Web:** these pages can be opened by URL while signed out. New Game, Game,
  New Character and Character show the sign-in panel (the signed-out message and
  both sign-in buttons, as on Home) in place of their content, and stay on the
  same page once the user signs in. Account goes Home instead.
- **iOS and Android:** these screens are only reachable from a signed-in Home,
  and signing out clears the navigation stack back to Home, so they never show
  while signed out.

**Before the sign-in state is known,** the app doesn't treat the user as signed
out, so a signed-in user never sees the sign-in buttons flash before their
content. The sign-in state has three values: unknown, signed out (including an
old anonymous session) and signed in.

- **Web:** the Firebase SDK restores a saved session asynchronously, and pages
  are prerendered without one, so the state starts unknown. It becomes known
  when `authStateReady()` resolves or `onAuthStateChanged` first reports. While
  it's unknown:
  - Home shows its title, subtitle and footer, and leaves the space for the
    sign-in buttons or lists empty, with a minimum height so the footer doesn't
    jump when they appear. There's no "Loading..." text, since the wait is
    usually a fraction of a second.
  - New Game, Game, New Character and Character show nothing in place of their
    content, rather than the sign-in panel.
  - Account waits, and goes Home only once the user is known to be signed out,
    so opening or reloading `/account` while signed in stays on the page.
- **iOS and Android:** the Firebase SDK restores the user synchronously at
  launch (`Auth.auth().currentUser`, `FirebaseAuth.getInstance().currentUser`),
  so the apps start from that user, counting an anonymous user as signed out,
  and the state is never unknown.

### Home

- App title "Trackerheart" and subtitle "An app to track GM & Player resources
  in Daggerheart".
- **Signed out:** "Sign in to track your Games and Characters.", then the "Sign
  in with Apple" and "Sign in with Google" buttons (see Sign-in), in place of
  both lists and their Add buttons.
- **Signed in:** the two lists below, and an **"Account"** link at the start of
  the footer (see Screens). Home lists the signed-in user's Games and
  Characters, and refetches them when a different user signs in.
- **"As GM, Your Games:"**: the user's Games, each opening its Game screen, or
  "You do not have any Games." Then an "Add New Game" button.
- **"As a Player, Your Characters:"**: the user's Characters, each opening its
  Character screen, or "You do not have any Characters." Then an "Add New
  Character" button.
- **Loading:** while the sign-in state is unknown, Home shows neither the
  sign-in buttons nor the lists (see Signed out). Once signed in:
  - **Web:** each list shows nothing until its first fetch finishes, then its
    items or its empty message, so "You do not have any Games." never flashes
    before the user's Games. The section headings and Add buttons show
    throughout. A failed fetch shows the empty message.
  - **iOS and Android:** each list shows "Loading..." until its first fetch
    finishes, then its items or its empty message. A failed fetch shows the
    empty message, as on the web.

### New Game and Game

One form serves both creating and editing a Game.

- Fields: **Game name** and **GM name**, both required and at most 100
  characters (see Name fields).
- **Invite Code** (existing Games only): read-only, shown with spaces between
  the characters (`A B C 1 2 3`), with a **Copy** button that copies the code
  without spaces. Confirm with "Invite Code copied." or report "Unable to copy,
  please try again." On Android 13 and later, skip the confirmation: the system
  shows its own clipboard preview, which would cover the Snackbar.
- **Fear**: tappable skull icons, 0 to 12, starting at 0 for a new Game.
- Buttons: **Delete** (existing Games only) and **Save**, side by side and
  equally wide, with Delete on the left and Save on the right. A new Game has
  only Save, at the same width and centered.
  - Save on a new Game creates it and opens its Game screen showing "Game
    saved." The Game screen replaces New Game, so Back from it skips the empty
    form. Save on an existing Game shows "Game saved." On failure show "Error
    saving, please try again."
  - On an existing Game, Save is disabled until the form differs from the saved
    Game, so an unchanged form never writes to Firestore. Spaces added around
    the names don't count as a change, since saving trims them. Save is also
    disabled while a save is in progress.
  - If the saved Game changes while the form is open (on the web, from another
    tab of the same browser), the form shows the new values unless it has
    unsaved edits, which it keeps.
  - Delete asks "Are you sure you want to delete <name>? This cannot be undone."
    It deletes the Game, frees its Invite Code, and removes every Character from
    it, then returns Home, so Back can't return to the deleted Game. On failure
    show "Error deleting, please try again."
  - Leaving the screen with unsaved edits, by Back or any link, asks "Discard
    changes?" with **Discard** and **Keep Editing**. On the web, reloading or
    closing the tab shows the browser's own prompt instead.
- **"Characters in game: <count>"** (only when there are any): each joined
  Character's name and player name, with Hope, Hit Points, Stress and Armor
  Slots shown read-only and updating whenever the player saves. Each has a
  **Remove from Game** button that asks "Remove <character> from <game>?"

### New Character and Character

One form serves both creating and editing a Character.

- Fields: **Character name** and **Player name**, both required and at most 100
  characters (see Name fields).
- **Hope**: tappable heart icons, 0 to 6.
- **Hit Points** (cross icon), **Stress** (star icon) and **Armor Slots**
  (shield icon): each has a **Max** picker (0 to 12) and tappable icons from 0
  to 12, where icons beyond Max are shown disabled. The Max picker sits on the
  same row as the resource's name, at the far end, above the icons. Lowering Max
  below the marked count lowers the marked count to match.
- Buttons: **Delete** (existing Characters only) and **Save**, with the same
  behavior and messages as the Game form ("Character saved."). Delete also
  removes the Character from its Game.
- **When the Character is in a Game:** "This character is part of <game> by
  <GM name>", the GM's **Fear** shown read-only and updating whenever the GM
  saves, and a **Leave Game** button that asks "Leave <game>?"
- **When it isn't:** a **Join a Game** form with an **Invite Code** field and a
  **Join Game** button. Show "No Game found with that Share Code." or "Unable to
  join this Game. Please try again." The screen switches to the joined Game as
  soon as the join succeeds. Accept the code in any case and with or without
  spaces. The field is required and must hold exactly 6 letters or digits once
  whitespace is ignored (`ABC123`, `abc123` and `A B C 1 2 3` are all valid);
  check this before reading Firestore:
  - **Web:** `required` plus `pattern='\s*(?:[0-9A-Za-z]\s*){6}'` on the input,
    with a `title` naming the expected format, so the browser blocks the submit.
  - **iOS and Android:** disable **Join Game** until the field, with whitespace
    removed and uppercased, matches `^[0-9A-Z]{6}$`. Use the same check as the
    repository's share-code normalization (`ShareCode.normalize`).
- Only saved Characters can join or leave Games.

### Account

Opened from the "Account" link in Home's footer. Like every screen but Home, it
has a Back arrow and the License & Credits and How To Play footer. It needs a
signed-in user: signing out or deleting the account from it returns Home, signed
out.

- **"Signed in with <provider> as <email>"**, for example "Signed in with Google
  as rowan@example.com". When both providers are linked, name both, Apple first:
  "Signed in with Apple and Google as rowan@example.com". The email is the
  Firebase user's email address, which for an Apple ID using "Hide My Email" is
  its relay address.
- **"Link Apple to Google account"** or **"Link Google to Apple account"**,
  naming the provider that isn't linked yet and then the one that is, and
  nothing once both are. It runs that provider's sign-in and links it to this
  account, then shows "<provider> linked." (for example "Apple linked."). If
  that provider already has its own account, it shows the message under "Linking
  an account that's already in use" (see Sign-in). Cancelling shows nothing; any
  other failure shows "Unable to sign in, please try again."
- **Sign Out** signs out and returns Home, signed out. It doesn't ask first.
- **Delete Account** asks "Delete your account and all your Games and
  Characters? This cannot be undone." If confirmed:
  1. The user signs in again with a linked provider, since deleting the account
     needs a recent sign-in. If Apple is linked, use Apple, because its sign-in
     also provides the token step 3 revokes; otherwise use Google. Cancelling
     stops the delete and shows nothing.
  2. Delete every Game and Character the user owns (see "Deleting an account" in
     `docs/data-model.md`).
  3. If Apple is linked, revoke the user's Apple token. Apple requires this on
     iOS; the web and Android apps do it too, so an account is deleted the same
     way everywhere.
  4. Delete the Firebase Auth user and return Home, signed out.

  If any step fails, stay on the Account screen and show "Error deleting, please
  try again." Trying again redoes every step, so it finishes a delete that
  stopped partway.

Files for each app:

- **Web:** `web/src/pages/account.tsx`, at `/account`.
- **iOS:** `Views/AccountView.swift` and `Views/AccountViewModel.swift`, pushed
  as `Route.account`.
- **Android:** `ui/account/AccountScreen.kt` and
  `ui/account/AccountViewModel.kt`, at `Route.Account`.

### License & Credits

- The "Daggerheart Compatible" banner and Daggerheart logo, both in
  `web/public/`.
- This text, with working links: "This product includes material from the
  Daggerheart System Reference Document 1.0, © Critical Role, LLC, under the
  terms of the Darrington Press Community Gaming License
  (https://darringtonpress.com/license)." and "More information available at:
  https://www.daggerheart.com".
- The MIT License for the rest of the software, as in
  `web/src/pages/license.tsx` and the repo's `LICENSE` file.

### How To Play

- A walkthrough of the app for a GM and a player, as in
  `web/src/pages/how-to-play.tsx`: create a Game, share its Invite Code, set
  Fear and watch the Characters in it; create a Character, join a Game and save
  changes during play.
- A screenshot of each step, in `web/public/how-to-play/`, each with alt text
  describing what it shows. They follow one example: the GM Rowan runs a Game
  called Sablewood, and the player Jules joins it with a Character called
  Marlowe Fablewind.
- **Native apps:** take the screenshots in the app itself rather than reusing
  the web's, and keep them in the app's own resources. iOS keeps them in the
  `HowToPlay` folder of its asset catalog, captured on an iPhone with the
  in-memory repository, and words the walkthrough for an app on a device rather
  than a browser. Android keeps them in `res/drawable-nodpi/` as
  `how_to_play_<step>.png`, captured on a Pixel emulator with the in-memory
  repository and resized to 720px wide, and words the walkthrough as iOS does.

### Privacy Policy

The web app only, at `/privacy` (`web/src/pages/privacy.tsx`), with the Back
arrow and the License & Credits and How To Play footer. It works while signed
out. The App Store, Google Play and Google's OAuth consent screen all link to
`https://trackerheart.com/privacy`.

- **Linked from** the sign-in panel (under the sign-in buttons) and the Account
  screen. The iOS and Android apps link to the web page, opening it in the
  system browser, rather than having a screen of their own.
- **"Last updated <date>"** at the top. Change the date whenever the wording
  changes.
- **What it says** covers all three apps, and must match what they actually do:
  - Firebase Authentication stores each user's Apple or Google account ID, email
    address, linked providers, and the name and photo the provider shares, which
    the apps never use.
  - Firestore stores the Games and Characters the user creates, including the
    names they type (see `docs/data-model.md`).
  - A GM sees the Characters that join their Games; players see their Game's
    name, GM name and Fear, as does anyone signed in with its Invite Code.
  - There are no ads, analytics or sale of data.
  - Google (Firebase) processes the data, and the web host keeps its usual
    request logs.
  - Delete Account on the Account screen deletes the user's data and account.
  - How to contact us.
- **Keep it current.** Adding a field, a third-party SDK, analytics or another
  sign-in provider to any app means updating this page in the same change.

## Name fields

The four name fields (Game name, GM name, Character name, Player name) accept at
most 100 characters, because `firebase/firestore.rules` rejects longer names
(see `docs/data-model.md`). Each field stops accepting text at the limit,
including pasted text, so a save never fails on length.

- **Web:** `maxLength` on the input, from `MAX_NAME_LENGTH` in
  `web/src/utils/utils.ts`.
- **iOS and Android:** cut the text to 100 characters as it's entered.

The limit counts UTF-16 units, as the rules and the web's `maxLength` do, so
most emoji count as two or more. On iOS, count `text.utf16`, not `text.count`.
The native apps never split a surrogate pair, so a cut name is always valid
text.

## Status messages

Short messages such as "Game saved.", "Error saving, please try again." and
"Invite Code copied." appear briefly as a toast, then hide themselves. A toast
always shows in the same place on screen, wherever the page is scrolled, rather
than next to the button that triggered it. Each toast can be dismissed early,
uses a blue color for success and red for errors, and is announced by screen
readers.

Sign-in and the Account screen add these:

| Message                                                                                                                                     | Tone    | Shown when                                                      |
| ------------------------------------------------------------------------------------------------------------------------------------------- | ------- | --------------------------------------------------------------- |
| "Unable to sign in, please try again."                                                                                                      | error   | signing in or linking fails                                     |
| "This email is already used with <other provider>. Sign in with <other provider>, then link <this provider> from your Account."             | error   | signing in finds the email already used with the other provider |
| "<provider> linked."                                                                                                                        | success | linking Apple or Google succeeds                                |
| "That <provider> account already has its own Trackerheart account. To link it here, sign in with <provider> and delete that account first." | error   | linking finds the provider already has its own account          |
| "Error deleting, please try again."                                                                                                         | error   | any step of Delete Account fails, including signing in again    |

Cancelling a sign-in, a link or the sign-in again before deleting shows no
message.

- **Web:** a Flowbite `Toast` (`web/src/components/Toast.tsx`), fixed to the
  viewport with its top edge 100px below the top of the viewport and centered
  horizontally. It shows for 3 seconds.
- **iOS:** SwiftUI has no system toast, so show a small rounded banner over the
  top of the screen: centered horizontally, just below the navigation bar, with
  8pt of spacing from it. This is where iOS shows its own short-lived
  notifications. Attach it to the screen's content, not to a control, so it
  stays put while the content scrolls. Show it for 3 seconds, slide or fade it
  in and out, and post an `AccessibilityNotification.Announcement` with the
  message.
- **Android:** use the Material 3 `Snackbar`, shown through a `SnackbarHost` in
  the screen's `Scaffold`. Keep its default position at the bottom of the
  screen, above the system bar insets. Use `SnackbarDuration.Short` and
  `withDismissAction = true`, and set the colors for each tone. TalkBack
  announces a Snackbar automatically.

## Confirmation dialogs

Delete, Remove from Game, Leave Game, "Discard changes?" and Delete Account each
ask in a dialog with the question, a confirm button and a cancel button.
Dismissing the dialog any other way counts as cancel. Delete Account asks
"Delete your account and all your Games and Characters? This cannot be undone."
with the same buttons as the other delete dialogs. Sign Out doesn't ask.

- **Web:** `ConfirmDialog` (`web/src/components/ConfirmDialog.tsx`), a Flowbite
  `Modal`. A visually hidden title names it for screen readers: "Delete Game",
  "Delete Character", "Remove from Game", "Leave Game", "Unsaved Changes" or
  "Delete Account". Escape, its close (X) button and clicking outside it all
  cancel.
- **iOS and Android:** the system alert dialog, which screen readers announce
  with its text. Dismissing it the platform's usual way cancels.

## Resource icons

Every resource is a row of icons. Rows of 12 wrap after the sixth icon (not
including zero).

Editable rows also start with a 0 icon, the same `zero` icon (a slashed circle)
for every resource. It is filled when the value is 0 and is never disabled, even
when Max is 0. Tapping it sets the value to 0, so there is no separate Clear
button. Their first row holds 0 to 6, and the second row holds 7 to 12, lined up
under 1 to 6, so nothing sits under the 0. Each editable icon's accessible label
is its number, and its tooltip (a `title` on the web) says what value it will be
set to: "1 Hit Point", "2 Hit Points", "3 Stress", and for the 0 icon "0 Hit
Points". Disabled icons have no tooltip. Read-only rows have no 0 icon.

| Resource    | Icon   | Slots                 |
| ----------- | ------ | --------------------- |
| Fear        | skull  | 12                    |
| Hope        | heart  | 6                     |
| Hit Points  | cross  | 12, enabled up to Max |
| Stress      | star   | 12, enabled up to Max |
| Armor Slots | shield | 12, enabled up to Max |
| (any, 0)    | zero   | 1, editable rows only |

Each icon has three states: **filled** (marked), **empty** (available) and
**disabled** (beyond Max). Tapping an icon sets the value to that icon's number.
The states differ only in color:

| State    | Fill             | Stroke    |
| -------- | ---------------- | --------- |
| filled   | blue (`#467ff7`) | `#ffffff` |
| empty    | none             | `#ffffff` |
| disabled | none             | `#999999` |

The SVGs are in `web/public/icons/`, one per icon (`<icon>.svg`). Each holds
only the shape (a 2px round-capped stroke on a 24×24 viewBox), drawn with
`stroke="currentColor"` and no fill. Apps set the fill and stroke for each state
in code rather than keeping a file per state. Native apps convert the SVGs to
their platform's vector format (an Xcode asset catalog, Android vector
drawables) rather than redrawing them. Where the platform can only tint an image
with one color, as with Xcode template images, split each icon into a fill layer
and an outline layer and tint each one.

## Visual design

| Token      | Hex       | Used for                                                      |
| ---------- | --------- | ------------------------------------------------------------- |
| purple     | `#6946a6` | screen background                                             |
| gray       | `#f3f5f8` | body text                                                     |
| gold       | `#e7c74b` | large text: app title                                         |
| gold-light | `#ffdf20` | small text: section headings, Character names, Game names     |
| teal       | `#83cdc2` | large text: subtitles; dividers                               |
| teal-light | `#96f7e4` | small text: links, License text, "This character is part of…" |
| blue       | `#467ff7` | filled resource icons                                         |
| blue-dark  | `#1447e6` | text inside input fields                                      |

Text must contrast with its background by at least 4.5:1, or 3:1 for large text
(24px/pt/sp or larger, or 18.66 and bold). On purple, gold (4.18:1) and teal
(3.79:1) only pass as large text, so smaller gold or teal text uses its `-light`
token. Blue (3.72:1 on white) fails for input text, so inputs use blue-dark
(6.83:1).

The web and iOS apps follow this table. The Android app should use it from the
start.

Fonts: **TikTok Sans** for headings and **Geist** for body text, both from
Google Fonts.

### Mobile layout

The iOS and Android apps are for phones only, in portrait only.

- **Phones only:** there are no tablet layouts. On iOS, target iPhone only
  (`TARGETED_DEVICE_FAMILY = 1`), so iPads run the app at iPhone size in
  compatibility mode. On Android, exclude tablets from distribution in the Play
  Console device catalog.
- **Portrait only:** no landscape or upside-down portrait. On iOS, set
  `UISupportedInterfaceOrientations` to `UIInterfaceOrientationPortrait` only.
  On Android, set `android:screenOrientation="portrait"` on the activity.
  Android 16 and later ignore this on large screens, so layouts must still work
  if stretched wider.
- **Full width:** don't copy the web's fixed 340px content column
  (`web/src/components/Wrapper.tsx`). Content fills the screen width inside the
  safe area (iOS) or system bar insets (Android), with 16pt (iOS) or 16dp
  (Android) of horizontal padding.

### App icons

`docs/trackerheart_logo.webp` is the source for every app icon: a purple heart
with a dagger and a rising arrow, 1920×1920 with a transparent background. Copy
it into each app's project and resize it there; don't redraw it, and don't
reference the file in `docs/` from a build.

- **iOS:** a 1024×1024 PNG in the app icon set of the Xcode asset catalog. App
  Store icons can't be transparent, so flatten the logo onto a solid white
  background.
- **Android:** an adaptive icon. The logo is the foreground layer, scaled down
  so the whole heart fits inside the 66×66 dp safe zone of the 108×108 dp
  canvas; the background layer is a solid white color. Also provide a monochrome
  layer for themed icons.
- **Web:** replace `web/public/favicon.ico`, and add a 180×180 Apple touch icon
  and 192×192 and 512×512 PNG icons. The web icons can keep the transparent
  background.

Xcode asset catalogs and Android Studio's Image Asset tool don't accept WebP, so
convert to PNG first, for example `sips -s format png` on macOS.

## Data

`docs/data-model.md` defines every collection, field, range and write sequence,
and `firebase/firestore.rules` rejects anything else. In particular:

- **Deletes are permanent.** There is no soft delete and no `deleted_at` field.
- **There is no REST API.** Apps read and write Firestore directly through the
  Firebase SDK, and the security rules authorize every request.
- **Documents hold exactly the fields listed.** Adding a field, even an optional
  one, makes the write fail. Changing the schema means changing the rules, their
  tests, the data model doc and every app together.
- Timestamps (`createdAt`, `lastModifiedAt`) are always set by the server.
