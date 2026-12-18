package expo.modules.tolarialinkedfolders

/** A three-way merge of the last agreed tree with the working copy and the linked folder. */
object LinkedPlan {
  /** Changes on one side carry over; any entry changed differently on both sides is a conflict. */
  fun merge(base: Map<String, String>, local: Map<String, String>, external: Map<String, String>): Map<String, String> {
    val result = HashMap<String, String>()
    for (path in base.keys + local.keys + external.keys) {
      if (path.isEmpty()) throw LinkedInvalidStateException()
      mergedEntry(base[path], local[path], external[path])?.let { result[path] = it }
    }
    requireMergedParents(result)
    return result
  }

  private fun mergedEntry(base: String?, local: String?, external: String?): String? = when {
    local == external -> local
    local == base -> external
    external == base -> local
    else -> throw LinkedConflictException()
  }

  // A deleted or replaced parent cannot silently swallow a new child on the other side.
  private fun requireMergedParents(entries: Map<String, String>) {
    for (path in entries.keys) {
      val parts = path.split("/")
      for (count in 1 until parts.size) {
        if (entries[parts.take(count).joinToString("/")] != LINKED_DIRECTORY) throw LinkedConflictException()
      }
    }
  }
}

/** Where a merged entry's content comes from. */
data class LinkedConflictOrigin(val remote: Boolean, val path: String)

/**
 * The merge with the user's choices: "local" (the default), "remote", or "both", which keeps the
 * folder's version beside the app's as "name (conflict n).ext". Mirrors LinkedConflictPlan.swift.
 */
class LinkedConflictPlan(
  private val base: Map<String, String>,
  private val local: Map<String, String>,
  private val remote: Map<String, String>,
  private val choices: Map<String, String> = emptyMap(),
) {
  val merged = HashMap<String, String>()
  val origins = HashMap<String, LinkedConflictOrigin>()
  val conflicts = ArrayList<String>()

  init {
    visitChildren("")
  }

  private fun visitChildren(prefix: String) {
    val names = (base.keys + local.keys + remote.keys)
      .filter { it.startsWith(prefix) }
      .mapNotNull { it.substring(prefix.length).split("/").firstOrNull()?.takeIf(String::isNotEmpty) }
      .toSortedSet()
    val occupied = names.toMutableSet()
    for (name in names) visit(prefix + name, occupied)
  }

  private fun visit(path: String, occupied: MutableSet<String>) {
    if (path.split("/").size >= 128) throw LinkedInvalidStateException()
    val left = subtree(local, path)
    val right = subtree(remote, path)
    val ancestor = subtree(base, path)
    if (left == right || right == ancestor) return copy(left, path, path, remote = false)
    if (left == ancestor) return copy(right, path, path, remote = true)
    if (local[path] == LINKED_DIRECTORY && remote[path] == LINKED_DIRECTORY &&
      (base[path] == null || base[path] == LINKED_DIRECTORY)
    ) {
      merged[path] = LINKED_DIRECTORY
      origins[path] = LinkedConflictOrigin(false, path)
      visitChildren("$path/")
      return
    }
    conflicts.add(path)
    choose(path, left, right, occupied)
  }

  private fun choose(path: String, left: Map<String, String>, right: Map<String, String>, occupied: MutableSet<String>) {
    when (choices[path]) {
      "remote" -> copy(right, path, path, remote = true)
      "both" -> {
        copy(left, path, path, remote = false)
        copy(right, path, if (left.isEmpty()) path else conflictName(path, occupied), remote = true)
      }
      null, "local" -> copy(left, path, path, remote = false)
      else -> throw LinkedInvalidStateException()
    }
  }

  private fun copy(entries: Map<String, String>, from: String, to: String, remote: Boolean) {
    for ((path, value) in entries) {
      val destination = to + path.substring(from.length)
      merged[destination] = value
      origins[destination] = LinkedConflictOrigin(remote, path)
    }
  }
}

private fun subtree(entries: Map<String, String>, path: String): Map<String, String> =
  entries.filterKeys { it == path || it.startsWith("$path/") }

private fun conflictName(path: String, occupied: MutableSet<String>): String {
  val name = path.substringAfterLast("/")
  val dot = name.lastIndexOf('.')
  // Matches URL.pathExtension: a leading dot is part of the name, not an extension.
  val suffix = if (dot > 0) name.substring(dot) else ""
  val stem = name.dropLast(suffix.length)
  var index = 1
  var candidate = "$stem (conflict $index)$suffix"
  while (candidate in occupied) {
    index += 1
    candidate = "$stem (conflict $index)$suffix"
  }
  occupied.add(candidate)
  return path.dropLast(name.length) + candidate
}
