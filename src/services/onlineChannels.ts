import { User } from 'firebase/auth';
import {
  addDoc,
  collection,
  deleteDoc,
  doc,
  getDoc,
  limit,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';
import { db, handleFirestoreError, OperationType } from '../firebase';
import { ChatMessage, ChatThread } from '../types';

const CODE_ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

export function generateJoinCode(length = 6): string {
  let result = '';
  for (let i = 0; i < length; i++) {
    result += CODE_ALPHABET.charAt(
      Math.floor(Math.random() * CODE_ALPHABET.length)
    );
  }
  return result;
}

function sanitizeId(raw: string): string {
  return raw.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 120);
}

export async function syncUserProfileToFirestore(
  user: User,
  preferredDisplayName?: string
): Promise<string> {
  const path = `users/${user.uid}`;
  const ref = doc(db, 'users', user.uid);
  const displayName = (
    preferredDisplayName?.trim() ||
    user.displayName?.trim() ||
    user.email?.split('@')[0] ||
    'User'
  ).slice(0, 60);
  const email = (user.email || `${user.uid}@users.local`).slice(0, 120);
  const photoUrl = user.photoURL ? user.photoURL.slice(0, 500) : undefined;

  try {
    const snap = await getDoc(ref);
    if (!snap.exists()) {
      await setDoc(ref, {
        uid: user.uid,
        displayName,
        email,
        ...(photoUrl ? { photoUrl } : {}),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      return displayName;
    } else {
      const existingName = snap.data()?.displayName;
      const nextName =
        preferredDisplayName?.trim() || existingName || displayName;
      await updateDoc(ref, {
        displayName: nextName.slice(0, 60),
        ...(photoUrl ? { photoUrl } : {}),
        updatedAt: serverTimestamp(),
      });
      return nextName;
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function updateFirestoreDisplayName(
  user: User,
  displayName: string
): Promise<void> {
  const clean = displayName.trim().slice(0, 60);
  if (!clean) return;
  const path = `users/${user.uid}`;
  try {
    await updateDoc(doc(db, 'users', user.uid), {
      displayName: clean,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export function subscribeJoinedChannels(
  uid: string,
  onUpdate: (channels: ChatThread[]) => void
): () => void {
  const path = `users/${uid}/joinedChannels`;
  const q = query(
    collection(db, 'users', uid, 'joinedChannels'),
    orderBy('joinedAt', 'desc'),
    limit(50)
  );
  return onSnapshot(
    q,
    (snapshot) => {
      const list: ChatThread[] = snapshot.docs.map((d) => {
        const data = d.data();
        return {
          id: `online_${data.channelId}`,
          title: String(data.name || 'Online Channel'),
          mode: 'Online',
          endpoint: `Code: ${data.joinCode}`,
          isOnline: true,
          channelId: String(data.channelId),
          joinCode: String(data.joinCode),
          ownerId: String(data.ownerId || ''),
          unreadCount: 0,
          messages: [],
        };
      });
      onUpdate(list);
    },
    (error) => {
      handleFirestoreError(error, OperationType.LIST, path);
    }
  );
}

export async function createOnlineChannel(
  user: User,
  rawName: string,
  displayName: string
): Promise<ChatThread> {
  const name = rawName.trim().slice(0, 60);
  if (!name) {
    throw new Error('Channel name cannot be empty.');
  }
  const cleanUser = (displayName || user.displayName || 'User').slice(0, 60);
  const channelId = sanitizeId(`ch_${Date.now()}_${generateJoinCode(4)}`);

  let joinCode = generateJoinCode(6);
  for (let i = 0; i < 4; i++) {
    const existingCode = await getDoc(doc(db, 'channelCodes', joinCode));
    if (!existingCode.exists()) break;
    joinCode = generateJoinCode(6);
  }

  const batch = writeBatch(db);
  batch.set(doc(db, 'channels', channelId), {
    name,
    joinCode,
    ownerId: user.uid,
    ownerName: cleanUser,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  });
  batch.set(doc(db, 'channelCodes', joinCode), {
    channelId,
    name,
    ownerId: user.uid,
    createdAt: serverTimestamp(),
  });
  batch.set(doc(db, 'channels', channelId, 'members', user.uid), {
    uid: user.uid,
    displayName: cleanUser,
    role: 'owner',
    joinCode,
    joinedAt: serverTimestamp(),
  });
  batch.set(doc(db, 'users', user.uid, 'joinedChannels', channelId), {
    channelId,
    name,
    joinCode,
    ownerId: user.uid,
    joinedAt: serverTimestamp(),
  });

  try {
    await batch.commit();
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `channels/${channelId}`);
  }

  return {
    id: `online_${channelId}`,
    title: name,
    mode: 'Online',
    endpoint: `Code: ${joinCode}`,
    isOnline: true,
    channelId,
    joinCode,
    ownerId: user.uid,
    unreadCount: 0,
    messages: [],
  };
}

export async function joinOnlineChannelByCode(
  user: User,
  rawCode: string,
  displayName: string
): Promise<ChatThread> {
  const code = rawCode.trim().toUpperCase().replace(/[^A-Z0-9]/g, '');
  if (code.length < 6 || code.length > 12) {
    throw new Error('Enter a valid 6-character channel joining code.');
  }

  let codeSnap;
  try {
    codeSnap = await getDoc(doc(db, 'channelCodes', code));
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, `channelCodes/${code}`);
  }

  if (!codeSnap.exists()) {
    throw new Error(`No online channel found with code ${code}.`);
  }

  const codeData = codeSnap.data();
  const channelId = String(codeData.channelId);
  const name = String(codeData.name || 'Online Channel');
  const ownerId = String(codeData.ownerId || '');
  const cleanUser = (displayName || user.displayName || 'User').slice(0, 60);

  const [memberSnap, joinedSnap] = await Promise.all([
    getDoc(doc(db, 'channels', channelId, 'members', user.uid)).catch(() => null),
    getDoc(doc(db, 'users', user.uid, 'joinedChannels', channelId)).catch(() => null),
  ]);

  if (memberSnap?.exists() && joinedSnap?.exists()) {
    return {
      id: `online_${channelId}`,
      title: name,
      mode: 'Online',
      endpoint: `Code: ${code}`,
      isOnline: true,
      channelId,
      joinCode: code,
      ownerId,
      unreadCount: 0,
      messages: [],
    };
  }

  const batch = writeBatch(db);
  if (!memberSnap || !memberSnap.exists()) {
    batch.set(doc(db, 'channels', channelId, 'members', user.uid), {
      uid: user.uid,
      displayName: cleanUser,
      role: ownerId === user.uid ? 'owner' : 'member',
      joinCode: code,
      joinedAt: serverTimestamp(),
    });
  }
  if (!joinedSnap || !joinedSnap.exists()) {
    batch.set(doc(db, 'users', user.uid, 'joinedChannels', channelId), {
      channelId,
      name,
      joinCode: code,
      ownerId,
      joinedAt: serverTimestamp(),
    });
  }

  try {
    await batch.commit();
  } catch (error) {
    handleFirestoreError(
      error,
      OperationType.WRITE,
      `channels/${channelId}/members/${user.uid}`
    );
  }

  return {
    id: `online_${channelId}`,
    title: name,
    mode: 'Online',
    endpoint: `Code: ${code}`,
    isOnline: true,
    channelId,
    joinCode: code,
    ownerId,
    unreadCount: 0,
    messages: [],
  };
}

export function subscribeChannelMessages(
  channelId: string,
  currentUid: string,
  onMessages: (msgs: ChatMessage[]) => void
): () => void {
  const path = `channels/${channelId}/messages`;
  const q = query(
    collection(db, 'channels', channelId, 'messages'),
    orderBy('createdAt', 'asc'),
    limit(100)
  );
  return onSnapshot(
    q,
    (snapshot) => {
      const msgs: ChatMessage[] = snapshot.docs.map((d) => {
        const data = d.data();
        const ts =
          data.createdAt instanceof Timestamp
            ? data.createdAt
                .toDate()
                .toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
            : '';
        const replyRaw =
          typeof data.replyPreview === 'string' && data.replyPreview
            ? data.replyPreview
            : undefined;
        return {
          id: d.id,
          sender: String(data.senderName || 'User'),
          senderId: String(data.senderId || ''),
          text: String(data.text || ''),
          timestamp: ts,
          isOwn: data.senderId === currentUid,
          replyTo: replyRaw
            ? {
                id: 'reply',
                sender: replyRaw.split(':')[0] || 'Reply',
                text: replyRaw.includes(':')
                  ? replyRaw.slice(replyRaw.indexOf(':') + 1).trim()
                  : replyRaw,
              }
            : undefined,
        };
      });
      onMessages(msgs);
    },
    (error) => {
      handleFirestoreError(error, OperationType.LIST, path);
    }
  );
}

export async function sendChannelMessage(
  channelId: string,
  user: User,
  displayName: string,
  text: string,
  replyPreview?: string
): Promise<void> {
  const cleanText = text.trim().slice(0, 2000);
  if (!cleanText) return;
  const path = `channels/${channelId}/messages`;
  try {
    await addDoc(collection(db, 'channels', channelId, 'messages'), {
      senderId: user.uid,
      senderName: (displayName || user.displayName || 'User').slice(0, 60),
      text: cleanText,
      ...(replyPreview
        ? { replyPreview: replyPreview.slice(0, 240) }
        : {}),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function leaveOrDeleteOnlineChannel(
  user: User,
  thread: ChatThread
): Promise<void> {
  const channelId = thread.channelId;
  if (!channelId) return;

  try {
    await deleteDoc(doc(db, 'users', user.uid, 'joinedChannels', channelId));
    await deleteDoc(doc(db, 'channels', channelId, 'members', user.uid)).catch(
      () => {}
    );
    if (thread.ownerId === user.uid && thread.joinCode) {
      await deleteDoc(doc(db, 'channelCodes', thread.joinCode)).catch(() => {});
      await deleteDoc(doc(db, 'channels', channelId)).catch(() => {});
    }
  } catch (error) {
    handleFirestoreError(
      error,
      OperationType.DELETE,
      `users/${user.uid}/joinedChannels/${channelId}`
    );
  }
}
