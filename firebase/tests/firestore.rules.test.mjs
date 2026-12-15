// Tests every allow and deny path in firestore.rules against the Firestore
// emulator. Run with `npm test`, which starts the emulator first.
import {readFileSync} from 'node:fs';
import {after, before, beforeEach, describe, test} from 'node:test';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

const GM = 'gm-uid';
const PLAYER = 'player-uid';
const STRANGER = 'stranger-uid';

const GAME_ID = 'game-1';
const SHARE_CODE = 'ABC123';
const CHARACTER_ID = 'character-1';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'demo-trackerheart',
    firestore: {
      rules: readFileSync(
        new URL('../firestore.rules', import.meta.url),
        'utf8',
      ),
    },
  });
});

after(() => testEnv.cleanup());

beforeEach(() => testEnv.clearFirestore());

// The rules accept only Google and Apple users, so every test user signs in
// with one of them, and both providers are used across the tests.
const PROVIDERS = {
  [GM]: 'google.com',
  [PLAYER]: 'apple.com',
  [STRANGER]: 'google.com',
};

function signedInAs(uid, provider) {
  return testEnv
    .authenticatedContext(uid, {firebase: {sign_in_provider: provider}})
    .firestore();
}

function db(uid) {
  return uid
    ? signedInAs(uid, PROVIDERS[uid])
    : testEnv.unauthenticatedContext().firestore();
}

function gameData(ownerUid, overrides = {}) {
  return {
    name: 'The Witherwild',
    gameMasterName: 'Sam',
    fear: 4,
    shareCode: SHARE_CODE,
    ownerUid,
    createdAt: serverTimestamp(),
    lastModifiedAt: serverTimestamp(),
    ...overrides,
  };
}

function characterData(ownerUid, overrides = {}) {
  return {
    name: 'Marlowe',
    playerName: 'Alex',
    hope: 2,
    hitPoints: 1,
    maxHitPoints: 6,
    stress: 0,
    maxStress: 6,
    armorSlots: 0,
    maxArmorSlots: 3,
    ownerUid,
    createdAt: serverTimestamp(),
    lastModifiedAt: serverTimestamp(),
    ...overrides,
  };
}

function mappingData(overrides = {}) {
  return {
    characterId: CHARACTER_ID,
    gameId: GAME_ID,
    playerUid: PLAYER,
    gmUid: GM,
    shareCode: SHARE_CODE,
    createdAt: serverTimestamp(),
    lastModifiedAt: serverTimestamp(),
    ...overrides,
  };
}

// The Game and its share code in one batch, as web/src/utils/firestore.ts
// writes them.
function createGameBatch(
  uid,
  {
    gameId = GAME_ID,
    code = SHARE_CODE,
    game = {},
    shareCode = {},
    signedIn = true,
  } = {},
) {
  const firestore = db(signedIn ? uid : undefined);
  const batch = writeBatch(firestore);
  batch.set(
    doc(firestore, 'Games', gameId),
    gameData(uid, {shareCode: code, ...game}),
  );
  batch.set(doc(firestore, 'ShareCodes', code), {
    gameId,
    ownerUid: uid,
    createdAt: serverTimestamp(),
    lastModifiedAt: serverTimestamp(),
    ...shareCode,
  });
  return batch.commit();
}

// Seeding bypasses the rules.
function seed(write) {
  return testEnv.withSecurityRulesDisabled((context) =>
    write(context.firestore()),
  );
}

function seedGame({gameId = GAME_ID, code = SHARE_CODE, ownerUid = GM} = {}) {
  return seed(async (firestore) => {
    await setDoc(
      doc(firestore, 'Games', gameId),
      gameData(ownerUid, {shareCode: code}),
    );
    await setDoc(doc(firestore, 'ShareCodes', code), {
      gameId,
      ownerUid,
      createdAt: serverTimestamp(),
      lastModifiedAt: serverTimestamp(),
    });
  });
}

function seedCharacter({characterId = CHARACTER_ID, ownerUid = PLAYER} = {}) {
  return seed((firestore) =>
    setDoc(doc(firestore, 'Characters', characterId), characterData(ownerUid)),
  );
}

function seedMapping(overrides = {}) {
  return seed((firestore) =>
    setDoc(
      doc(firestore, 'GameCharacters', CHARACTER_ID),
      mappingData(overrides),
    ),
  );
}

describe('Games', () => {
  test('GM creates a Game with its share code in one batch', async () => {
    await assertSucceeds(createGameBatch(GM));
  });

  test('a Game without its share code is rejected', async () => {
    await assertFails(setDoc(doc(db(GM), 'Games', GAME_ID), gameData(GM)));
  });

  test('a share code already held by another Game is rejected', async () => {
    await seedGame({gameId: 'other-game', ownerUid: STRANGER});
    await assertFails(createGameBatch(GM));
  });

  test('creating a Game requires sign-in', async () => {
    await assertFails(createGameBatch(GM, {signedIn: false}));
  });

  test('a Game owned by someone else is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {ownerUid: STRANGER}}));
  });

  test('Fear outside 0-12 is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {fear: 13}}));
    await assertFails(createGameBatch(GM, {game: {fear: -1}}));
  });

  test('a non-integer Fear is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {fear: 4.5}}));
  });

  test('a malformed share code is rejected', async () => {
    await assertFails(createGameBatch(GM, {code: 'abc123'}));
  });

  test('a name over 100 characters is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {name: 'x'.repeat(101)}}));
  });

  test('an empty Game name is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {name: ''}}));
    await seedGame();
    await assertFails(
      updateDoc(doc(db(GM), 'Games', GAME_ID), {
        name: '',
        lastModifiedAt: serverTimestamp(),
      }),
    );
  });

  test('an empty GM name is rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {gameMasterName: ''}}));
    await seedGame();
    await assertFails(
      updateDoc(doc(db(GM), 'Games', GAME_ID), {
        gameMasterName: '',
        lastModifiedAt: serverTimestamp(),
      }),
    );
  });

  test('client-set timestamps are rejected', async () => {
    await assertFails(
      createGameBatch(GM, {game: {createdAt: Timestamp.now()}}),
    );
    await assertFails(
      createGameBatch(GM, {shareCode: {createdAt: Timestamp.now()}}),
    );
    await assertFails(
      createGameBatch(GM, {shareCode: {lastModifiedAt: Timestamp.now()}}),
    );
  });

  test('extra fields are rejected', async () => {
    await assertFails(createGameBatch(GM, {game: {extra: true}}));
    await assertFails(createGameBatch(GM, {shareCode: {extra: true}}));
  });

  test('any signed-in user can get a Game by ID', async () => {
    await seedGame();
    await assertSucceeds(getDoc(doc(db(STRANGER), 'Games', GAME_ID)));
    await assertFails(getDoc(doc(db(undefined), 'Games', GAME_ID)));
  });

  test('listing Games must filter on the caller as owner', async () => {
    await seedGame();
    await assertSucceeds(
      getDocs(query(collection(db(GM), 'Games'), where('ownerUid', '==', GM))),
    );
    await assertFails(getDocs(collection(db(GM), 'Games')));
  });

  test('the GM updates the editable fields', async () => {
    await seedGame();
    await assertSucceeds(
      updateDoc(doc(db(GM), 'Games', GAME_ID), {
        fear: 7,
        lastModifiedAt: serverTimestamp(),
      }),
    );
  });

  test('updates must set lastModifiedAt from the server', async () => {
    await seedGame();
    await assertFails(updateDoc(doc(db(GM), 'Games', GAME_ID), {fear: 7}));
  });

  test('the share code and owner never change', async () => {
    await seedGame();
    const ref = doc(db(GM), 'Games', GAME_ID);
    await assertFails(
      updateDoc(ref, {shareCode: 'ZZZ999', lastModifiedAt: serverTimestamp()}),
    );
    await assertFails(
      updateDoc(ref, {ownerUid: STRANGER, lastModifiedAt: serverTimestamp()}),
    );
  });

  test('Fear updates outside 0-12 are rejected', async () => {
    await seedGame();
    await assertFails(
      updateDoc(doc(db(GM), 'Games', GAME_ID), {
        fear: 13,
        lastModifiedAt: serverTimestamp(),
      }),
    );
  });

  test('only the GM updates or deletes the Game', async () => {
    await seedGame();
    const ref = doc(db(STRANGER), 'Games', GAME_ID);
    await assertFails(
      updateDoc(ref, {fear: 7, lastModifiedAt: serverTimestamp()}),
    );
    await assertFails(deleteDoc(ref));
    await assertSucceeds(deleteDoc(doc(db(GM), 'Games', GAME_ID)));
  });
});

describe('ShareCodes', () => {
  test('any signed-in user can get a code, but no one can list them', async () => {
    await seedGame();
    await assertSucceeds(getDoc(doc(db(STRANGER), 'ShareCodes', SHARE_CODE)));
    await assertFails(getDoc(doc(db(undefined), 'ShareCodes', SHARE_CODE)));
    await assertFails(getDocs(collection(db(GM), 'ShareCodes')));
  });

  // A Game naming NEW000 as its code, with no ShareCodes entry yet, so each
  // test below fails only for the reason it names.
  function seedGameWithoutCode(ownerUid) {
    return seed((firestore) =>
      setDoc(
        doc(firestore, 'Games', GAME_ID),
        gameData(ownerUid, {shareCode: 'NEW000'}),
      ),
    );
  }

  function claimCode(code, overrides = {}) {
    return setDoc(doc(db(GM), 'ShareCodes', code), {
      gameId: GAME_ID,
      ownerUid: GM,
      createdAt: serverTimestamp(),
      lastModifiedAt: serverTimestamp(),
      ...overrides,
    });
  }

  test("the GM claims their Game's code", async () => {
    await seedGameWithoutCode(GM);
    await assertSucceeds(claimCode('NEW000'));
  });

  test("a code can't point at someone else's Game", async () => {
    await seedGameWithoutCode(STRANGER);
    await assertFails(claimCode('NEW000'));
  });

  test("a code can't belong to someone other than the caller", async () => {
    await seedGameWithoutCode(GM);
    await assertFails(claimCode('NEW000', {ownerUid: STRANGER}));
  });

  test("a Game can't hold a second code", async () => {
    await seedGame();
    await assertFails(claimCode('NEW000'));
  });

  test("a code can't point at a Game that doesn't exist", async () => {
    await assertFails(claimCode('NEW000'));
  });

  test("codes can't be updated", async () => {
    await seedGame();
    await assertFails(
      updateDoc(doc(db(GM), 'ShareCodes', SHARE_CODE), {gameId: 'other-game'}),
    );
  });

  test('only the owner deletes a code', async () => {
    await seedGame();
    await assertFails(deleteDoc(doc(db(STRANGER), 'ShareCodes', SHARE_CODE)));
    await assertSucceeds(deleteDoc(doc(db(GM), 'ShareCodes', SHARE_CODE)));
  });
});

describe('Characters', () => {
  test('a player creates a Character', async () => {
    await assertSucceeds(
      setDoc(
        doc(db(PLAYER), 'Characters', CHARACTER_ID),
        characterData(PLAYER),
      ),
    );
  });

  test('out-of-range values are rejected', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(setDoc(ref, characterData(PLAYER, {hope: 7})));
    await assertFails(setDoc(ref, characterData(PLAYER, {hitPoints: 7})));
    await assertFails(setDoc(ref, characterData(PLAYER, {stress: 7})));
    await assertFails(setDoc(ref, characterData(PLAYER, {armorSlots: 4})));
    await assertFails(setDoc(ref, characterData(PLAYER, {maxHitPoints: 13})));
  });

  test('extra fields and other owners are rejected', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(setDoc(ref, characterData(PLAYER, {extra: true})));
    await assertFails(setDoc(ref, characterData(STRANGER)));
  });

  test('client-set Character timestamps are rejected', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(
      setDoc(ref, characterData(PLAYER, {createdAt: Timestamp.now()})),
    );
    await assertFails(
      setDoc(ref, characterData(PLAYER, {lastModifiedAt: Timestamp.now()})),
    );
    await seedCharacter();
    await assertFails(updateDoc(ref, {hope: 3}));
    await assertFails(
      updateDoc(ref, {hope: 3, lastModifiedAt: Timestamp.now()}),
    );
  });

  test('names are limited to 100 UTF-16 units', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    // each emoji is two UTF-16 units
    await assertFails(
      setDoc(ref, characterData(PLAYER, {name: '😀'.repeat(51)})),
    );
    await assertSucceeds(
      setDoc(ref, characterData(PLAYER, {name: '😀'.repeat(50)})),
    );
  });

  test('an empty Character name is rejected', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(setDoc(ref, characterData(PLAYER, {name: ''})));
    await seedCharacter();
    await assertFails(
      updateDoc(ref, {name: '', lastModifiedAt: serverTimestamp()}),
    );
  });

  test('an empty player name is rejected', async () => {
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(setDoc(ref, characterData(PLAYER, {playerName: ''})));
    await seedCharacter();
    await assertFails(
      updateDoc(ref, {playerName: '', lastModifiedAt: serverTimestamp()}),
    );
  });

  test('the owner gets a Character; strangers and the GM of no Game do not', async () => {
    await seedCharacter();
    await assertSucceeds(getDoc(doc(db(PLAYER), 'Characters', CHARACTER_ID)));
    await assertFails(getDoc(doc(db(STRANGER), 'Characters', CHARACTER_ID)));
    await assertFails(getDoc(doc(db(GM), 'Characters', CHARACTER_ID)));
  });

  test("the GM gets a Character that joined their Game, but can't list them", async () => {
    await seedGame();
    await seedCharacter();
    await seedMapping();
    await assertSucceeds(getDoc(doc(db(GM), 'Characters', CHARACTER_ID)));
    await assertFails(getDocs(collection(db(GM), 'Characters')));
  });

  test('listing Characters must filter on the caller as owner', async () => {
    await seedCharacter();
    await assertSucceeds(
      getDocs(
        query(
          collection(db(PLAYER), 'Characters'),
          where('ownerUid', '==', PLAYER),
        ),
      ),
    );
    await assertFails(getDocs(collection(db(PLAYER), 'Characters')));
  });

  test('the owner updates the editable fields', async () => {
    await seedCharacter();
    await assertSucceeds(
      updateDoc(doc(db(PLAYER), 'Characters', CHARACTER_ID), {
        hitPoints: 3,
        lastModifiedAt: serverTimestamp(),
      }),
    );
  });

  test('the owner never changes, and out-of-range updates are rejected', async () => {
    await seedCharacter();
    const ref = doc(db(PLAYER), 'Characters', CHARACTER_ID);
    await assertFails(
      updateDoc(ref, {ownerUid: STRANGER, lastModifiedAt: serverTimestamp()}),
    );
    await assertFails(
      updateDoc(ref, {hitPoints: 7, lastModifiedAt: serverTimestamp()}),
    );
  });

  test('only the owner updates or deletes a Character, not even the GM', async () => {
    await seedGame();
    await seedCharacter();
    await seedMapping();
    for (const uid of [STRANGER, GM]) {
      const ref = doc(db(uid), 'Characters', CHARACTER_ID);
      await assertFails(
        updateDoc(ref, {hope: 3, lastModifiedAt: serverTimestamp()}),
      );
      await assertFails(deleteDoc(ref));
    }
    await assertSucceeds(
      deleteDoc(doc(db(PLAYER), 'Characters', CHARACTER_ID)),
    );
  });
});

describe('GameCharacters', () => {
  beforeEach(async () => {
    await seedGame();
    await seedCharacter();
  });

  test('a player joins a Game with its share code', async () => {
    await assertSucceeds(
      setDoc(doc(db(PLAYER), 'GameCharacters', CHARACTER_ID), mappingData()),
    );
  });

  test('the GM must match the share code owner', async () => {
    await assertFails(
      setDoc(
        doc(db(PLAYER), 'GameCharacters', CHARACTER_ID),
        mappingData({gmUid: STRANGER}),
      ),
    );
  });

  test('the share code must name the Game', async () => {
    await seedGame({gameId: 'other-game', code: 'OTHER1'});
    await assertFails(
      setDoc(
        doc(db(PLAYER), 'GameCharacters', CHARACTER_ID),
        mappingData({shareCode: 'OTHER1'}),
      ),
    );
  });

  test("a player can't join with someone else's Character", async () => {
    await assertFails(
      setDoc(
        doc(db(STRANGER), 'GameCharacters', CHARACTER_ID),
        mappingData({playerUid: STRANGER}),
      ),
    );
  });

  test('playerUid must be the caller', async () => {
    await assertFails(
      setDoc(
        doc(db(PLAYER), 'GameCharacters', CHARACTER_ID),
        mappingData({playerUid: STRANGER}),
      ),
    );
  });

  test("a player can't replace another player's mapping", async () => {
    await seedMapping({playerUid: STRANGER});
    await assertFails(
      setDoc(doc(db(PLAYER), 'GameCharacters', CHARACTER_ID), mappingData()),
    );
  });

  test('the document ID must be the characterId', async () => {
    await assertFails(
      setDoc(doc(db(PLAYER), 'GameCharacters', 'other-id'), mappingData()),
    );
  });

  test('client-set timestamps and extra fields are rejected', async () => {
    const ref = doc(db(PLAYER), 'GameCharacters', CHARACTER_ID);
    await assertFails(setDoc(ref, mappingData({createdAt: Timestamp.now()})));
    await assertFails(
      setDoc(ref, mappingData({lastModifiedAt: Timestamp.now()})),
    );
    await assertFails(setDoc(ref, mappingData({extra: true})));
  });

  test('the player switches to another Game', async () => {
    await seedMapping();
    await seedGame({gameId: 'game-2', code: 'GAME02', ownerUid: STRANGER});
    await assertSucceeds(
      setDoc(
        doc(db(PLAYER), 'GameCharacters', CHARACTER_ID),
        mappingData({gameId: 'game-2', gmUid: STRANGER, shareCode: 'GAME02'}),
      ),
    );
  });

  test("the GM can't rewrite a mapping", async () => {
    await seedMapping();
    await assertFails(
      setDoc(
        doc(db(GM), 'GameCharacters', CHARACTER_ID),
        mappingData({playerUid: GM}),
      ),
    );
  });

  test('the player and the GM read a mapping; strangers do not', async () => {
    await seedMapping();
    await assertSucceeds(
      getDoc(doc(db(PLAYER), 'GameCharacters', CHARACTER_ID)),
    );
    await assertSucceeds(getDoc(doc(db(GM), 'GameCharacters', CHARACTER_ID)));
    await assertFails(
      getDoc(doc(db(STRANGER), 'GameCharacters', CHARACTER_ID)),
    );
  });

  test('queries must filter on the caller as player or GM', async () => {
    await seedMapping();
    const mappings = (uid) => collection(db(uid), 'GameCharacters');
    await assertSucceeds(
      getDocs(
        query(
          mappings(GM),
          where('gameId', '==', GAME_ID),
          where('gmUid', '==', GM),
        ),
      ),
    );
    await assertSucceeds(
      getDocs(
        query(
          mappings(PLAYER),
          where('characterId', '==', CHARACTER_ID),
          where('playerUid', '==', PLAYER),
        ),
      ),
    );
    await assertFails(
      getDocs(query(mappings(GM), where('gameId', '==', GAME_ID))),
    );
  });

  test('the player leaves, or the GM removes the Character', async () => {
    await seedMapping();
    await assertFails(
      deleteDoc(doc(db(STRANGER), 'GameCharacters', CHARACTER_ID)),
    );
    await assertSucceeds(
      deleteDoc(doc(db(PLAYER), 'GameCharacters', CHARACTER_ID)),
    );
    await seedMapping();
    await assertSucceeds(
      deleteDoc(doc(db(GM), 'GameCharacters', CHARACTER_ID)),
    );
  });
});

describe('sign-in providers', () => {
  // Signed in anonymously, or with a provider the apps don't offer. The user
  // owns every document seeded below, so only the provider check denies them.
  const ANON = 'anonymous-uid';
  const anonymous = () => signedInAs(ANON, 'anonymous');
  const password = () => signedInAs(ANON, 'password');

  async function seedOwnedByAnon() {
    await seedGame({ownerUid: ANON});
    await seedCharacter({ownerUid: ANON});
    await seedMapping({playerUid: ANON, gmUid: ANON});
  }

  test('Google and Apple users are both accepted', async () => {
    for (const provider of ['google.com', 'apple.com']) {
      await testEnv.clearFirestore();
      await seedGame({ownerUid: 'any-uid'});
      const firestore = signedInAs('any-uid', provider);
      await assertSucceeds(getDoc(doc(firestore, 'Games', GAME_ID)));
      await assertSucceeds(
        updateDoc(doc(firestore, 'Games', GAME_ID), {
          fear: 2,
          lastModifiedAt: serverTimestamp(),
        }),
      );
    }
  });

  test('an anonymous user is denied on Games', async () => {
    const firestore = anonymous();
    const batch = writeBatch(firestore);
    batch.set(doc(firestore, 'Games', GAME_ID), gameData(ANON));
    batch.set(doc(firestore, 'ShareCodes', SHARE_CODE), {
      gameId: GAME_ID,
      ownerUid: ANON,
      createdAt: serverTimestamp(),
      lastModifiedAt: serverTimestamp(),
    });
    await assertFails(batch.commit());

    await seedOwnedByAnon();
    const ref = doc(firestore, 'Games', GAME_ID);
    await assertFails(getDoc(ref));
    await assertFails(
      getDocs(
        query(collection(firestore, 'Games'), where('ownerUid', '==', ANON)),
      ),
    );
    await assertFails(
      updateDoc(ref, {fear: 7, lastModifiedAt: serverTimestamp()}),
    );
    await assertFails(deleteDoc(ref));
  });

  test('an anonymous user is denied on ShareCodes', async () => {
    await seedOwnedByAnon();
    const ref = doc(anonymous(), 'ShareCodes', SHARE_CODE);
    await assertFails(getDoc(ref));
    await assertFails(deleteDoc(ref));
  });

  test('an anonymous user is denied on Characters', async () => {
    const firestore = anonymous();
    const ref = doc(firestore, 'Characters', CHARACTER_ID);
    await assertFails(setDoc(ref, characterData(ANON)));

    await seedOwnedByAnon();
    await assertFails(getDoc(ref));
    await assertFails(
      getDocs(
        query(
          collection(firestore, 'Characters'),
          where('ownerUid', '==', ANON),
        ),
      ),
    );
    await assertFails(
      updateDoc(ref, {hope: 3, lastModifiedAt: serverTimestamp()}),
    );
    await assertFails(deleteDoc(ref));
  });

  test('an anonymous user is denied on GameCharacters', async () => {
    await seedGame({ownerUid: GM});
    await seedCharacter({ownerUid: ANON});
    const firestore = anonymous();
    const ref = doc(firestore, 'GameCharacters', CHARACTER_ID);
    await assertFails(setDoc(ref, mappingData({playerUid: ANON})));

    await seedMapping({playerUid: ANON});
    await assertFails(getDoc(ref));
    await assertFails(
      getDocs(
        query(
          collection(firestore, 'GameCharacters'),
          where('characterId', '==', CHARACTER_ID),
          where('playerUid', '==', ANON),
        ),
      ),
    );
    // The mapping exists now, so this is an update.
    await assertFails(setDoc(ref, mappingData({playerUid: ANON})));
    await assertFails(deleteDoc(ref));
  });

  test('other providers are denied too', async () => {
    await seedOwnedByAnon();
    const firestore = password();
    await assertFails(getDoc(doc(firestore, 'Games', GAME_ID)));
    await assertFails(getDoc(doc(firestore, 'Characters', CHARACTER_ID)));
    await assertFails(getDoc(doc(firestore, 'GameCharacters', CHARACTER_ID)));
  });
});

describe('write sequences from web/src/utils/firestore.ts', () => {
  test('deleting a Game removes its code and mappings in one batch', async () => {
    await seedGame();
    await seedCharacter();
    await seedMapping();
    const firestore = db(GM);
    const batch = writeBatch(firestore);
    batch.delete(doc(firestore, 'Games', GAME_ID));
    batch.delete(doc(firestore, 'ShareCodes', SHARE_CODE));
    batch.delete(doc(firestore, 'GameCharacters', CHARACTER_ID));
    await assertSucceeds(batch.commit());
  });

  test('deleting a Character removes its mapping in one batch', async () => {
    await seedGame();
    await seedCharacter();
    await seedMapping();
    const firestore = db(PLAYER);
    const batch = writeBatch(firestore);
    batch.delete(doc(firestore, 'Characters', CHARACTER_ID));
    batch.delete(doc(firestore, 'GameCharacters', CHARACTER_ID));
    await assertSucceeds(batch.commit());
  });

  test("deleting a mapping that doesn't exist is rejected", async () => {
    await seedCharacter();
    await assertFails(
      deleteDoc(doc(db(PLAYER), 'GameCharacters', CHARACTER_ID)),
    );
  });
});
