# Security Specification & Payload Audit

## Data Invariants
1. User PII (`email`, `photoUrl`) lives solely inside `/users/{userId}` and is readable/writable only by `request.auth.uid == userId`.
2. `/channelCodes/{joinCode}` cannot be listed (`allow list: if false`); users can only fetch a specific code by exact ID (`allow get`).
3. Channel membership (`/channels/{channelId}/members/{memberUid}`) can only be created for the caller's own UID (`memberUid == request.auth.uid`), with `role == 'owner'` allowed solely when creating the channel as `ownerId`.
4. Channel messages (`/channels/{channelId}/messages/{messageId}`) require active membership in `/channels/{channelId}/members/$(request.auth.uid)` and `senderId == request.auth.uid`.
5. All document IDs match `^[a-zA-Z0-9_\-]+$` (<= 128 chars), and all strings enforce explicit length bounds and allowed-key checks.

## Dirty Dozen Payloads (Must All Return PERMISSION_DENIED)
1. Unauthenticated read on `/users/{uid}` -> DENIED.
2. Authenticated read of another user's `/users/{otherUid}` -> DENIED (PII Isolation).
3. User profile create with ghost field `isAdmin: true` -> DENIED (`hasOnly` check).
4. List query on `/channelCodes` -> DENIED (`allow list: if false`).
5. Join `/channels/{id}/members/{uid}` using fake `joinCode` not matching `/channelCodes/{joinCode}` -> DENIED.
6. Join `/channels/{id}/members/{uid}` attempting `role: 'owner'` when not channel owner -> DENIED.
7. Impersonate another member by creating `/channels/{id}/members/{otherUid}` -> DENIED.
8. Send message in `/channels/{id}/messages` without being a member -> DENIED.
9. Send message with spoofed `senderId != request.auth.uid` -> DENIED.
10. Send message with oversized 5000-char `text` -> DENIED (`size() <= 2000`).
11. Send message with spoofed client timestamp `createdAt` (`!= request.time`) -> DENIED.
12. Create channel with oversized >128 char document ID -> DENIED (`isValidId`).
