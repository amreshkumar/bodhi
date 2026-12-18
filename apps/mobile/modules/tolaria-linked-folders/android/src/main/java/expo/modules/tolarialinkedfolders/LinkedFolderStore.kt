package expo.modules.tolarialinkedfolders

import java.io.File
import java.net.URI

/**
 * Finds the link of a working copy. Working copies live under the app's documents (the vault
 * catalog's `Local Vaults/...`); link state lives apart from them, keyed by the copy's path.
 */
class LinkedFolderStore(
  private val documents: File,
  private val stateRoot: File,
  private val openFolder: (String) -> LinkedTree,
) {
  fun session(uri: String): LinkedSession {
    val relative = relativePath(uri)
    val key = linkedDigest(relative.toByteArray())
    return LinkedSession(File(documents, relative), relative, File(stateRoot, "$key.json"), openFolder)
  }

  /** The working copy already linked to [folder], so choosing the same folder twice reuses it. */
  fun workingCopyFor(folder: String): String? {
    val states = stateRoot.listFiles { file -> file.name.matches(Regex("[0-9a-f]{64}\\.json")) } ?: return null
    for (file in states) {
      val state = runCatching { LinkedState.parse(file.readText()) }.getOrNull() ?: continue
      if (state.folder != folder) continue
      val copy = File(documents, state.workingCopy)
      if (copy.isDirectory) return state.workingCopy
    }
    return null
  }

  fun sync(uri: String): Map<String, Boolean> {
    val link = session(uri)
    if (!link.isLinked) return mapOf("linked" to false, "changed" to false, "conflict" to false)
    return try {
      mapOf("linked" to true, "changed" to link.sync(), "conflict" to false)
    } catch (_: LinkedConflictException) {
      // A late compare-and-swap conflict may follow successful incoming writes.
      mapOf("linked" to true, "changed" to true, "conflict" to true)
    }
  }

  private fun relativePath(uri: String): String {
    val parsed = runCatching { URI(uri) }.getOrNull() ?: throw LinkedInvalidStateException("invalidPath")
    val valid = parsed.scheme == "file" && (parsed.host.isNullOrEmpty() || parsed.host == "localhost") &&
      parsed.userInfo == null && parsed.port == -1 && parsed.query == null && parsed.fragment == null
    val path = parsed.path?.trimEnd('/')
    if (!valid || path == null) throw LinkedInvalidStateException("invalidPath")
    val prefix = documents.path.trimEnd('/') + "/"
    if (!path.startsWith(prefix)) throw LinkedInvalidStateException("invalidPath")
    val relative = path.removePrefix(prefix)
    requireLinkedPath(relative)
    if (!relative.startsWith("Local Vaults/")) throw LinkedInvalidStateException("invalidPath")
    return relative
  }
}
