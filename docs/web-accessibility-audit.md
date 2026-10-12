# Web accessibility audit

Audit of the web app (`web/`) from 2026-10-11: 3 critical, 6 serious and 10
moderate or minor issues. Most of the critical and serious ones are color
contrast. Each issue ends with checkboxes for its fixes.

## How it was checked

- **Code review:** every page and component, plus the Flowbite `Modal` and
  `Toast` source they rely on.
- **axe-core 4.13:** run against all six pages in Jest/jsdom with the Firebase
  hooks mocked, including with the Join Game form and the Delete dialog open.
  jsdom can't compute colors, so axe's contrast rule was off.
- **Contrast:** computed separately from Tailwind v4's actual oklch values, with
  translucent layers blended in. Normal text needs 4.5:1; large text, icons,
  focus rings and control states need 3:1.
- **Not done:** no screen reader or real-browser run. The dialog's starting
  focus (issue 8) comes from reading the library code, not from testing it.

Issues 3 and 14 change `docs/requirements.md`, as may issue 10, so they also
affect the iOS and Android apps.

## Critical

### 1. Links nested inside buttons (invalid HTML)

In [Button.tsx:45-53](../web/src/components/Button.tsx#L45-L53), when the `link`
prop is set, the code renders `<button><a href>…</a></button>`. This affects
every Game and Character link on Home, both "Add New" buttons and the "not found
→ Home" buttons. axe reports `nested-interactive` (serious).

- Keyboard users hit two tab stops per item.
- Screen readers announce a button that contains a link.
- Pressing Space on the outer button does nothing.

- [x] When `link` is set, render a Next `<Link>` styled with `classes` instead
      of a `<button>`.

### 2. Toasts and dialogs are unreadable in OS dark mode

No `@custom-variant dark` is defined, so Flowbite's `dark:` classes follow
`prefers-color-scheme`.

- **Toast:** `className` only replaces `bg-white`, so `dark:bg-gray-800` still
  applies under the blue or red text. That gives 2.15:1 (success) and 2.28:1
  (error).
- **Dialog:** the message is `text-gray-500` on `dark:bg-gray-700`, which is
  2.13:1.

- [x] Add `@custom-variant dark (&:where(.dark, .dark *));` to
      [globals.css](../web/src/styles/globals.css) so `dark:` only applies with
      a `.dark` class, which the app never sets. Alternatively, give the toast
      and dialog explicit `dark:` colors.

### 3. Body-size text below 4.5:1

| Where                                                                                                 | Colors                   | Ratio |
| ----------------------------------------------------------------------------------------------------- | ------------------------ | ----- |
| "License & Credits" link, License page paragraphs and links                                           | teal `#83cdc2` on purple | 3.79  |
| Character names (18px) on Game screen, section headings (20px semibold), "This character is part of…" | gold `#e7c74b` on purple | 4.18  |
| Text typed into inputs                                                                                | `#467ff7` on white       | 3.72  |

The 24px subtitle and 30px title count as large text, so they pass. The blue
input text is mandated by `docs/requirements.md`, so changing it is a spec
change that also goes to the iOS and Android apps.

- [x] Use `teal-200` (5.52:1) for small teal text.
- [x] Use `yellow-300` (5.23:1) for small gold text.
- [x] Use `blue-700` (6.83:1) for input text, and update the spec.

## Serious

### 4. Button text on gradients

The default states fail; every hover state passes (5.05–7.01:1).

| Button                              | At label (center) | At end of gradient |
| ----------------------------------- | ----------------- | ------------------ |
| Primary (purple on yellow)          | 4.41              | 3.63               |
| Secondary and Copy (purple on teal) | **3.72**          | 2.86               |
| Destructive (light gray on red)     | 4.37              | 3.49               |

- [x] Use the hover text colors (`text-violet-900`, `text-teal-900`,
      `text-white`) as the default, or shift the destructive gradient darker
      (`red-600`→`red-800`).

### 5. Focus rings vanish inside the dialog

The gold ring on the dialog's white background is 1.66:1. The toast's close
button uses a `gray-300` ring at 1.47:1.

- [x] Use a purple ring (6.94:1) for controls on white.

### 6. Back button icon

Teal on `bg-white/20` over purple is 2.38:1
([BackButton.tsx:20](../web/src/components/BackButton.tsx#L20)).

- [x] Raise the icon's contrast to at least 3:1 (`teal-light`, 3.47:1).

### 7. Close (X) icons in the toast and dialog

`gray-400` on white is 2.60:1.

- [x] Use `gray-500` (4.84:1).

### 8. The dialog never reads its question aloud

In [ConfirmDialog.tsx](../web/src/components/ConfirmDialog.tsx), Flowbite's
`FloatingFocusManager` moves focus to the first focusable element, which is the
X button. The dialog is named "Delete Game" but has no `aria-describedby`, so
screen readers say "Delete Game, dialog, Close, button". The actual question is
skipped.

- [x] Add an `id` to the `<p>` and pass it as `aria-describedby` to `Modal`.
- [x] Set `initialFocus` to the cancel button so a stray Enter can't delete
      anything.

### 9. Pages have no distinct titles (WCAG 2.4.2)

Every page is "Trackerheart - A Daggerheart tracker app"
([\_app.tsx:10](../web/src/pages/_app.tsx#L10)). Next.js's route announcer reads
`document.title`, so screen readers hear the same thing on every navigation.

- [x] Add a per-page `<Head><title>`, such as "Sablewood | Trackerheart",
      "Marlowe Fairwind | Trackerheart" or "New Character | Trackerheart".

## Moderate

### 10. Filled and empty resource icons look alike

This is a usability concern, not a WCAG failure; it was first listed as serious.
WCAG 1.4.11 asks that a state indicator contrast 3:1 with the colors next to it,
not that the two states contrast with each other. The blue fill sits entirely
inside the white stroke, and blue against white is 3.72:1, so it passes.

The white stroke is the same in both states, though, so it shows where each icon
is but not whether it's marked. The only difference between filled and empty is
the icon's inside changing from purple to blue, and those are almost the same
lightness (1.86:1). In grayscale, or for someone with low vision or reduced
color perception, filled and empty icons can look much alike, and the area that
changes is small (28px icons, 2px stroke). This affects every Fear, Hope, HP,
Stress and Armor row, editable and read-only. It's visual only: screen readers
get the state from the radios and the "Fear: 3 of 12" labels.

- [x] View a Character screen in grayscale (macOS Accessibility > Display >
      Color Filters) and check whether marked Hit Points can be counted at a
      glance. If they can, close this item.
- ~~[ ] If not, change the fill to a lighter color, such as `blue-300` (3.83:1
  against purple) or the brand gold (4.18:1), and update the spec for all three
  apps.~~

### 11. Heading structure

Game, Character and Join Game jump from `h1` to `h3` (axe `heading-order` on 5
of 6 pages). The Game, Character and New screens also have no heading that names
the screen; only Home and License have an `h2`.

- [x] Add an `h2` per screen ("New Game", or the Game's name). The existing `h3`
      and `h4` headings then follow in order, so they keep their levels.

### 12. Three identical "Max" selects

All three Max pickers are named just "Max", and they sit inside a
`role="radiogroup"`, which should only contain radios
([ResourceIconsManager.tsx:49](../web/src/components/ResourceIconsManager.tsx#L49),
[ResourceIcons.tsx:97-101](../web/src/components/ResourceIcons.tsx#L97-L101)).

- [x] Name each select like "Max Hit Points" (done with visually hidden text in
      its label rather than `aria-label`).
- [x] Move the select out of the radiogroup, or put the radiogroup on the icon
      grid only, using `aria-labelledby` pointing at the visible label.

### 13. Invite Code markup is invalid

In [Game.tsx:142-161](../web/src/components/Game.tsx#L142-L161), the `<label>`
contains a `<div>`, which isn't phrasing content, and two labelable controls:
the input and the button.

- [x] Use `<label htmlFor>` on the input only, with the Copy button outside the
      label.
- [x] Name the button "Copy Invite Code".

### 14. Toasts are hard to catch

Errors disappear after 3 seconds, which is short for screen-magnifier and
screen-reader users. They are also announced via `role="alert"` on a node
inserted at that moment, which some screen readers miss. The 3-second timing is
in the spec.

- [x] Keep a persistent `role="status"` / `role="alert"` region mounted and only
      change its text.
- ~~[ ] Consider keeping error toasts until dismissed, or pausing the timer on
  hover or focus, and update the spec.~~

### 15. Repeated "Remove from Game" buttons

Each joined Character on the Game screen has a button with the same name.

- [x] Name each button after its Character, as "Remove from Game (Aster)", with
      the name in visually hidden text. This keeps the visible label at the
      start of the name, for voice control, which "Remove Aster from Game" would
      not.

## Minor

- [x] **16. Required fields:** mark them visually. The native `required` already
      covers screen readers. Done with "(required)" after each label, hidden
      from screen readers so they don't hear it twice.
- [x] **17. External links:** on the License page, `target="_blank"` links don't
      say they open a new tab. Add visible or `sr-only` text. Done with
      `sr-only` " (opens in a new tab)" in each link.
- [x] **18. Alt text:** change `alt="Daggerheart Compatible banner"` to the
      banner's text, "Daggerheart Compatible".
- [x] **19. "Loading...":** it isn't announced; wrap it in `role="status"`.

## Other

- [x] Verify `w-[340]` in
      [Wrapper.tsx:26](../web/src/components/Wrapper.tsx#L26) and
      [Wrapper.tsx:47](../web/src/components/Wrapper.tsx#L47). It has no unit,
      which probably produces invalid CSS (`width: 340`), so the 340px column
      likely isn't applied. Not an accessibility issue.
- [x] Add a lasting axe check to the Jest suite (`web/__tests__/a11y.test.tsx`).

## Already in good shape

- `lang="en"` is set and there is a `<main>` landmark.
- Text fields have real `<label>`s.
- Read-only resource rows use `role="img"` with a label like "Fear: 3 of 12",
  matching the spec.
- Resource rows are native radios, so arrow keys work and disabled radios are
  skipped.
- The dialog is a real `role="dialog"` with a focus trap and Escape to close.
- Every control has a visible focus style.
- Touch targets are at least 24×24px.
- Body text is 6.35:1, and the 30px title passes as large text.
