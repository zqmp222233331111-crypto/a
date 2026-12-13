import { describe, it, before, after, beforeEach } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} from '@firebase/rules-unit-testing';
import {
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp
} from 'firebase/firestore';

const PROJECT_ID = 'demo-no-project';
const DATABASE_ID = 'ai-studio-android-f3b28838-520c-4a66-97b4-b074c828d68a';

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

describe('Maya Firestore Security Rules', () => {
  it('denies unauthenticated read and write', async () => {
    const db = testEnv.unauthenticatedContext().firestore(DATABASE_ID);
    await assertFails(getDoc(doc(db, 'users', 'alice')));
    await assertFails(
      setDoc(doc(db, 'users', 'alice'), {
        userId: 'alice',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );
  });

  it('allows owner to create and update UserProfile including custom companion mode', async () => {
    const db = testEnv.authenticatedContext('alice').firestore(DATABASE_ID);
    const ref = doc(db, 'users', 'alice');

    await assertSucceeds(
      setDoc(ref, {
        userId: 'alice',
        name: 'Anika',
        gender: 'FEMALE',
        assistantName: 'মায়া',
        companionLevel: 'custom',
        customRelationship: 'Caring Sister',
        customDescription: 'Always gentle and supportive.',
        voiceId: 'Leda',
        voicePitch: 1.19,
        voiceSpeed: 1.03,
        language: 'bn',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    await assertSucceeds(
      updateDoc(ref, {
        companionLevel: 'youtube_growth',
        youtubeChannelUrl: 'https://www.youtube.com/@MayaCreatorBD',
        youtubeChannelId: 'UC1234567890abcdef',
        youtubeChannelTitle: 'Maya Tech Studio',
        youtubeNiche: 'Tech & AI',
        youtubeOAuthConnected: true,
        customDescription: 'Updated sweet companion style.',
        updatedAt: serverTimestamp()
      })
    );
  });

  it('denies cross-user profile read/write', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext('bob').firestore(DATABASE_ID);

    await assertSucceeds(
      setDoc(doc(aliceDb, 'users', 'alice'), {
        userId: 'alice',
        companionLevel: 'friend',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    await assertFails(getDoc(doc(bobDb, 'users', 'alice')));
    await assertFails(
      updateDoc(doc(bobDb, 'users', 'alice'), {
        name: 'Hacked',
        updatedAt: serverTimestamp()
      })
    );
  });

  it('rejects oversized customDescription or unallowed companionLevel', async () => {
    const db = testEnv.authenticatedContext('alice').firestore(DATABASE_ID);
    await assertFails(
      setDoc(doc(db, 'users', 'alice'), {
        userId: 'alice',
        companionLevel: 'stranger',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );
    await assertFails(
      setDoc(doc(db, 'users', 'alice'), {
        userId: 'alice',
        companionLevel: 'custom',
        customDescription: 'x'.repeat(1001),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );
  });

  it('allows owner chat, memories, and skills CRUD matching app field names', async () => {
    const db = testEnv.authenticatedContext('alice').firestore(DATABASE_ID);

    await assertSucceeds(
      setDoc(doc(db, 'users', 'alice', 'chat', 'm1'), {
        userId: 'alice',
        fromUser: true,
        text: 'আজকের কিশোরগঞ্জ আবহাওয়া কেমন?',
        imageUri: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    await assertSucceeds(
      setDoc(doc(db, 'users', 'alice', 'memories', 'mem1'), {
        userId: 'alice',
        title: 'Hometown',
        detail: 'Kishoreganj',
        category: 'personal',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    const skillRef = doc(db, 'users', 'alice', 'skills', 'sk1');
    await assertSucceeds(
      setDoc(skillRef, {
        userId: 'alice',
        title: 'Daily Checkin',
        category: 'Custom',
        instruction: 'Say good morning warmly.',
        enabled: true,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    await assertSucceeds(
      updateDoc(skillRef, {
        enabled: false,
        updatedAt: serverTimestamp()
      })
    );

    await assertSucceeds(deleteDoc(skillRef));
  });

  it('allows signed-in creators to publish and read public wardrobe outfits while blocking cross-user modification', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore(DATABASE_ID);
    const bobDb = testEnv.authenticatedContext('bob').firestore(DATABASE_ID);
    const anonDb = testEnv.unauthenticatedContext().firestore(DATABASE_ID);

    const ref = doc(aliceDb, 'wardrobe', 'w1');
    await assertSucceeds(
      setDoc(ref, {
        creatorUid: 'alice',
        creatorName: 'Alice',
        name: 'Royal Jamdani Saree',
        category: 'saree',
        description: 'Classic red and gold saree',
        modelUrl: 'https://example.com/saree.glb',
        dressingStepsPipe: 'Pick|Blouse|Drape|Jewelry',
        isPublic: true,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    await assertSucceeds(getDoc(doc(bobDb, 'wardrobe', 'w1')));
    await assertFails(getDoc(doc(anonDb, 'wardrobe', 'w1')));
    await assertFails(
      updateDoc(doc(bobDb, 'wardrobe', 'w1'), {
        name: 'Tampered',
        updatedAt: serverTimestamp()
      })
    );
    await assertFails(deleteDoc(doc(bobDb, 'wardrobe', 'w1')));
    await assertSucceeds(deleteDoc(ref));
  });
});

