import {act, renderHook} from '@testing-library/react';
import useDraft from './useDraft';

interface Form {
  name: string;
  fear: number;
}

// Like the Game and Character forms, Save trims names.
const toInput = (draft: Form): Form => ({...draft, name: draft.name.trim()});

const saved: Form = {name: 'Ember', fear: 0};

function renderDraft(initialSaved = saved) {
  return renderHook(({saved}) => useDraft(saved, toInput), {
    initialProps: {saved: initialSaved},
  });
}

describe('useDraft', () => {
  it('starts from the saved values, unchanged', () => {
    const {result} = renderDraft();

    expect(result.current.draft).toEqual(saved);
    expect(result.current.isDirty).toBe(false);
  });

  it('merges updates into the draft', () => {
    const {result} = renderDraft();

    act(() => result.current.update({fear: 3}));
    expect(result.current.draft).toEqual({name: 'Ember', fear: 3});
    expect(result.current.isDirty).toBe(true);

    act(() => result.current.update({fear: 0}));
    expect(result.current.isDirty).toBe(false);
  });

  it("doesn't count edits that saving would undo", () => {
    const {result} = renderDraft();

    act(() => result.current.update({name: '  Ember  '}));
    expect(result.current.draft.name).toBe('  Ember  ');
    expect(result.current.isDirty).toBe(false);
  });

  it('replaces the draft with setDraft', () => {
    const {result} = renderDraft();

    act(() => result.current.setDraft({name: 'Ash', fear: 1}));
    expect(result.current.draft).toEqual({name: 'Ash', fear: 1});
  });

  it('follows the saved values while there are no unsaved edits', () => {
    const {result, rerender} = renderDraft();

    rerender({saved: {name: 'Ember', fear: 5}});
    expect(result.current.draft).toEqual({name: 'Ember', fear: 5});
    expect(result.current.isDirty).toBe(false);
  });

  it('keeps unsaved edits when the saved values change', () => {
    const {result, rerender} = renderDraft();
    act(() => result.current.update({name: 'Ash'}));

    rerender({saved: {name: 'Ember', fear: 5}});
    expect(result.current.draft).toEqual({name: 'Ash', fear: 0});
    expect(result.current.isDirty).toBe(true);
  });

  it('is unchanged once its own edits are saved', () => {
    const {result, rerender} = renderDraft();
    act(() => result.current.update({name: ' Ash '}));

    rerender({saved: {name: 'Ash', fear: 0}});
    expect(result.current.isDirty).toBe(false);
  });

  it('ignores a new saved object with the same values', () => {
    const {result, rerender} = renderDraft();
    act(() => result.current.update({fear: 2}));

    rerender({saved: {...saved}});
    expect(result.current.draft).toEqual({name: 'Ember', fear: 2});
  });
});
