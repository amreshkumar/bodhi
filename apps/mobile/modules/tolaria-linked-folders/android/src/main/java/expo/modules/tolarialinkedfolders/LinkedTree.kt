package expo.modules.tolarialinkedfolders

import java.io.InputStream
import java.security.MessageDigest

/** One side of a linked folder: the app's working copy or the folder the user picked. */
interface LinkedTree {
  /** Every entry below the root, by vault-relative path: [LINKED_DIRECTORY] or a content digest. */
  fun snapshot(): Map<String, String>

  /** The entry's current fingerprint, read fresh, or null when nothing is there. */
  fun fingerprint(path: String): String?

  fun read(path: String): ByteArray

  /** Creates one directory; its parent must already exist. */
  fun createDirectory(path: String)

  /** Creates or replaces a file; its parent must already exist. */
  fun write(path: String, data: ByteArray)

  /** Removes a file or an empty directory. */
  fun remove(path: String)

  fun isEmptyDirectory(path: String): Boolean
}

fun linkedDigest(data: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(data))

fun linkedDigest(stream: InputStream): String {
  val digest = MessageDigest.getInstance("SHA-256")
  stream.use { input ->
    val buffer = ByteArray(65_536)
    while (true) {
      val read = input.read(buffer)
      if (read < 0) break
      digest.update(buffer, 0, read)
    }
  }
  return hex(digest.digest())
}

private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

/**
 * Moves [this] tree from [previous] to [desired], copying new content from [source]. Every step
 * first checks the entry still holds what the snapshot said (compare-and-swap), so a change made
 * meanwhile stops the pass with a conflict instead of being overwritten.
 */
fun LinkedTree.apply(desired: Map<String, String>, previous: Map<String, String>, source: LinkedTree) {
  val removals = previous.keys.filter { needsRemoval(previous[it], desired[it]) }.sortedByDescending { it.length }
  for (path in removals) removeExpected(path, previous[path])
  val removed = removals.toSet()
  for (path in desired.keys.sorted()) {
    val value = desired[path] ?: continue
    if (previous[path] == value) continue
    copyExpected(path, value, if (path in removed) null else previous[path], source)
  }
}

private fun needsRemoval(previous: String?, desired: String?): Boolean =
  desired == null || (previous == LINKED_DIRECTORY) != (desired == LINKED_DIRECTORY)

private fun LinkedTree.removeExpected(path: String, expected: String?) {
  if (fingerprint(path) != expected) throw LinkedConflictException()
  if (expected == LINKED_DIRECTORY && !isEmptyDirectory(path)) throw LinkedConflictException()
  remove(path)
}

private fun LinkedTree.copyExpected(path: String, value: String, expected: String?, source: LinkedTree) {
  if (fingerprint(path) != expected) throw LinkedConflictException()
  if (value == LINKED_DIRECTORY) {
    createDirectory(path)
    return
  }
  val data = source.read(path)
  if (linkedDigest(data) != value) throw LinkedConflictException()
  write(path, data)
}
