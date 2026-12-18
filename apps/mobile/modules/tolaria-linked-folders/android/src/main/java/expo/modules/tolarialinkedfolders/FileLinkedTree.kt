package expo.modules.tolarialinkedfolders

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.util.UUID

/** The app-owned working copy (or a backup), on the app's own storage. */
class FileLinkedTree(val root: File) : LinkedTree {
  override fun snapshot(): Map<String, String> {
    requireRoot()
    val result = HashMap<String, String>()
    collect(root, "", result)
    return result
  }

  private fun collect(folder: File, prefix: String, result: MutableMap<String, String>) {
    val children = folder.listFiles() ?: throw LinkedInvalidStateException("unreadableFolder")
    for (child in children) {
      if (isSkippedLinkedName(child.name)) continue
      val path = prefix + child.name
      result[path] = fingerprintOf(child) ?: continue
      if (result[path] == LINKED_DIRECTORY) collect(child, "$path/", result)
    }
  }

  override fun fingerprint(path: String): String? = fingerprintOf(file(path))

  private fun fingerprintOf(entry: File): String? {
    val nioPath = entry.toPath()
    if (Files.isSymbolicLink(nioPath)) throw LinkedInvalidStateException("symbolicLink")
    if (!Files.exists(nioPath, LinkOption.NOFOLLOW_LINKS)) return null
    if (Files.isDirectory(nioPath, LinkOption.NOFOLLOW_LINKS)) return LINKED_DIRECTORY
    if (!Files.isRegularFile(nioPath, LinkOption.NOFOLLOW_LINKS)) throw LinkedInvalidStateException("specialFile")
    return linkedDigest(entry.inputStream())
  }

  override fun read(path: String): ByteArray = file(path).readBytes()

  override fun createDirectory(path: String) {
    if (!file(path).mkdir()) throw LinkedConflictException()
  }

  override fun write(path: String, data: ByteArray) {
    val target = file(path)
    // Staged beside the root, never inside it, so a crash cannot leave a stray note behind.
    val staging = File(root.parentFile, ".tolaria-linked-${UUID.randomUUID()}.tmp")
    try {
      writeDurably(staging, data)
      Files.move(staging.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } finally {
      staging.delete()
    }
  }

  override fun remove(path: String) {
    if (!file(path).delete()) throw LinkedConflictException()
  }

  override fun isEmptyDirectory(path: String): Boolean = file(path).list()?.isEmpty() ?: false

  private fun file(path: String): File {
    var result = root
    for (part in requireLinkedPath(path)) {
      result = File(result, part)
      if (Files.isSymbolicLink(result.toPath())) throw LinkedInvalidStateException("symbolicLink")
    }
    return result
  }

  private fun requireRoot() {
    if (Files.isSymbolicLink(root.toPath()) || !root.isDirectory) throw LinkedInvalidStateException("missingRoot")
  }
}
