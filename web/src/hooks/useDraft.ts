import {useState} from 'react';
import {hasChanges} from '../utils/utils';

// A form's edits, held until Save and compared with the saved values.
//
// toInput turns the draft into what Save would write (for example trimming
// names), so edits that saving would undo don't count as changes.
//
// When the saved values change, the draft follows them unless the user has
// unsaved edits of their own. Only the owner can save, so the changes come
// from this tab's own save, from another tab of the same browser, which
// shares its sign-in, or from another browser or app signed in to the same
// account. Signing out in one tab signs out every tab, which replaces the form
// with the sign-in panel, so a draft never outlives its user's sign-in.
export default function useDraft<T extends object>(
  saved: T,
  toInput: (draft: T) => T,
) {
  const [draft, setDraft] = useState(saved);
  const [previousSaved, setPreviousSaved] = useState(saved);

  if (hasChanges(saved, previousSaved)) {
    setPreviousSaved(saved);
    if (!hasChanges(toInput(draft), previousSaved)) {
      setDraft(saved);
    }
  }

  const update = (changes: Partial<T>) =>
    setDraft((current) => ({...current, ...changes}));

  return {draft, setDraft, update, isDirty: hasChanges(toInput(draft), saved)};
}
