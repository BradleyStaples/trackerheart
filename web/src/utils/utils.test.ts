import {createShareCode, hasChanges, NOT_BLANK_PATTERN} from './utils';

describe('hasChanges', () => {
  const saved = {name: 'Ember', hope: 2};

  it('is false when every value matches', () => {
    expect(hasChanges({...saved}, saved)).toBe(false);
  });

  it('is true when any value differs', () => {
    expect(hasChanges({...saved, hope: 3}, saved)).toBe(true);
    expect(hasChanges({...saved, name: 'Ash'}, saved)).toBe(true);
  });

  // Callers trim names before comparing, so hasChanges itself sees spaces.
  it('compares strings exactly', () => {
    expect(hasChanges({...saved, name: ' Ember '}, saved)).toBe(true);
  });
});

describe('NOT_BLANK_PATTERN', () => {
  // Browsers anchor input patterns to the whole value.
  const notBlank = new RegExp(`^(?:${NOT_BLANK_PATTERN})$`);

  it('accepts a name with any non-space character', () => {
    expect(notBlank.test('Ember')).toBe(true);
    expect(notBlank.test('  Ember  ')).toBe(true);
  });

  it('rejects an empty or all-space name', () => {
    expect(notBlank.test('')).toBe(false);
    expect(notBlank.test('   ')).toBe(false);
  });
});

describe('createShareCode', () => {
  it('returns 6 digits or uppercase letters', () => {
    for (let i = 0; i < 1000; i++) {
      expect(createShareCode()).toMatch(/^[0-9A-Z]{6}$/);
    }
  });

  it('discards random bytes of 252 or more', () => {
    // 252 and 255 would map to 0 and 3 if kept; 1 maps to "1".
    const bytes = [252, 255, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1];
    const spy = jest
      .spyOn(crypto, 'getRandomValues')
      .mockImplementation((array) => {
        (array as Uint8Array).set(bytes);
        return array;
      });
    try {
      expect(createShareCode()).toBe('111111');
    } finally {
      spy.mockRestore();
    }
  });

  it('draws more bytes when too many are discarded', () => {
    const batches = [
      [0, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255, 255],
      [35, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20],
    ];
    const spy = jest
      .spyOn(crypto, 'getRandomValues')
      .mockImplementation((array) => {
        (array as Uint8Array).set(batches.shift()!);
        return array;
      });
    try {
      expect(createShareCode()).toBe('0ZABCD');
    } finally {
      spy.mockRestore();
    }
  });
});
