package expo.modules.tolarialinkedfolders

/** Both sides changed the same entry, or a side changed between our check and our write. */
class LinkedConflictException(message: String = "linkedConflict") : Exception(message)

/** Stored state, a path or a tree that sync must never act on. */
class LinkedInvalidStateException(message: String = "linkedInvalidState") : Exception(message)

/** Fingerprint of a directory in a snapshot; files are SHA-256 hex digests. */
const val LINKED_DIRECTORY = "directory"

private val skippedNames = setOf(".git", "node_modules", ".ds_store")

/** Never mirrored in either direction, matching the iOS linked folder. */
fun isSkippedLinkedName(name: String): Boolean = name.lowercase() in skippedNames

/**
 * Names another app put in the folder that a vault path cannot hold. They are left alone (not
 * synced) rather than stopping every sync of the vault.
 */
fun isPortableLinkedName(name: String): Boolean =
  name.isNotEmpty() && name != "." && name != ".." && !name.contains('\\') && !name.contains('/') && !name.contains('\u0000')

/** A vault-relative path made of plain segments; `.git` is never addressed. */
fun requireLinkedPath(path: String): List<String> {
  if (path.isEmpty() || path.startsWith("/") || path.contains('\\') || path.contains('\u0000')) {
    throw LinkedInvalidStateException("invalidPath")
  }
  val parts = path.split("/")
  for (part in parts) {
    if (part.isEmpty() || part == "." || part == "..") throw LinkedInvalidStateException("invalidPath")
    if (part.lowercase() == ".git") throw LinkedInvalidStateException("reservedPath")
  }
  return parts
}
