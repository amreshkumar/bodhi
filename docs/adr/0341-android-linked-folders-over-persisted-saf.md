# 0341: Android linked folders over a persisted SAF grant

Date: 2026-12-18
Status: Proposed. Supersedes the "Android remains copy-only" line of ADR 0217;
leaves its iOS design unchanged.

## Context

On Android, adding a folder copied it into the app once (ADR 0216). Notes added to
the folder later never appeared, and choosing the folder again added a second copy.
ADR 0217 gave iOS a linked folder and deferred Android "until an equivalent
persisted SAF adapter is verified". Android's folder picker (`OPEN_DOCUMENT_TREE`,
through `expo-file-system`) already persists a read/write grant to the tree.

## Decision

Android gets the same model as iOS: an app-owned working copy, linked to the picked
folder, reconciled both ways by a three-way merge. It lives in a separate,
Android-only Expo module, `tolaria-linked-folders` (`TolariaLinkedFolders`), not in
`TolariaWorkspaceAccess`. Making that module exist on Android would switch every
in-app save to its native write journal, which Android does not have; in-app saves
keep using the existing JavaScript path unchanged.

- **Same rules as iOS.** The Kotlin `LinkedPlan`, `LinkedConflictPlan`,
  `LinkedConflictPublication` and the tree `apply` port the Swift code rule for rule:
  SHA-256 fingerprints, compare-and-swap before every write or delete, empty-only
  directory removal, no `.git`, `node_modules` or `.DS_Store`, a baseline that only
  advances once both sides finish, and journaled conflict resolutions with backups
  (newest three kept, others pruned after seven days).
- **The folder side** (`DocumentLinkedTree`) asks the document provider afresh on
  every lookup. A listing the provider marks `EXTRA_LOADING`, or one with duplicate
  names, stops the pass: a partial listing must never read as deletions. New files
  are created with a neutral MIME type, and a provider that renames them is undone.
  Every write is read back and its digest checked. The picked folder must still
  exist and be a folder, a listing row without an id or name stops the pass, and a
  folder that suddenly lists nothing while the baseline holds notes stops the pass
  instead of emptying the working copy. Names a vault path cannot hold (a
  backslash, say) are left alone rather than blocking every sync. A folder is
  listed again right before it is deleted, since providers delete recursively.
- **Link state** lives in the app's private `app_tolaria_linked_folders` directory,
  keyed by the working copy's documents-relative path (`Local Vaults/...` only). It
  records the tree URI, so choosing an already linked folder reopens its copy
  instead of adding another.
- **JavaScript** reaches either platform through `optionalLinkedFolderModule()`.
  Scheduling, the save barrier, conflict review and status are unchanged
  (`useLinkedFolderSync`, `linkedWorkspace.ts`).
- Copies made before this change stay copy-only. Choosing their folder again
  creates a linked copy, as on iOS.

## Consequences

Storage is duplicated, and every sync hashes both trees, at most once a minute
while the app is in front. This is fine for note vaults; a size/date cache can come
later if large attachment folders make it slow. Sync over a cloud provider is only
as current as the provider's local copy. Android has no file coordination like
`NSFileCoordinator`; compare-and-swap checks and the read-back narrow, but do not
close, the window in which another app writes at the same moment. A write that
races is caught on the next pass as a conflict or a fresh change, never silently
dropped from the baseline.

Writes into the picked folder are not atomic: SAF has no atomic replace, and
delete-then-rename would turn a crash into a silent deletion on the next pass.
A crash mid-write leaves a short file in the folder; the next pass reports it as
a conflict, and the review shows its text, so keeping the app's version restores
it. Deleting every note in the folder from elsewhere stops sync until the vault
is chosen again. A provider that rewrites a name (FAT cards and `:`, `?`, `*`)
makes that file conflict on every pass until it is renamed.

## Verification

JVM tests (`modules/tolaria-linked-folders/android/src/test`) cover the Swift test
cases: merges, conflicts, choices, renames, hidden files, a missing folder, crash
recovery of a journaled resolution and backup pruning. `managedLocalStorage.test.ts`
covers linking instead of copying and reusing a linked copy. Provider behaviour
needs a device or emulator: link an empty folder, add a note outside the app,
return to the app, and edit in the app and check the folder.
