package expo.modules.tolarialinkedfolders

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.UUID

private const val PREVIEW_LIMIT = 32_000

data class LinkedConflictVersion(val kind: String, val text: String, val truncated: Boolean) {
  fun json(): JSONObject = JSONObject().put("kind", kind).put("text", text).put("truncated", truncated)
}

data class LinkedConflictReview(
  val base: Map<String, String>,
  val local: Map<String, String>,
  val remote: Map<String, String>,
  val files: List<Triple<String, LinkedConflictVersion, LinkedConflictVersion>>,
) {
  fun json(): String {
    val files = JSONArray()
    for ((path, local, remote) in this.files) {
      files.put(JSONObject().put("path", path).put("local", local.json()).put("remote", remote.json()))
    }
    return JSONObject().put("base", JSONObject(base)).put("local", JSONObject(local)).put("remote", JSONObject(remote))
      .put("files", files).toString()
  }

  companion object {
    /** Only the three trees matter for resolving; the previews are for the person choosing. */
    fun parse(text: String): LinkedConflictReview {
      val json = JSONObject(text)
      return LinkedConflictReview(
        stringMap(json.getJSONObject("base")),
        stringMap(json.getJSONObject("local")),
        stringMap(json.getJSONObject("remote")),
        emptyList(),
      )
    }
  }
}

fun LinkedSession.reviewConflicts(): LinkedConflictReview = withState { state, external ->
  val local = FileLinkedTree(cache)
  val before = local.snapshot()
  val remote = external.snapshot()
  val plan = LinkedConflictPlan(state.baseline, before, remote)
  val files = plan.conflicts.map { Triple(it, conflictPreview(local, it), conflictPreview(external, it)) }
  Pair(state, LinkedConflictReview(state.baseline, before, remote, files))
}

/** False when either side changed since the review: the person must look again. */
fun LinkedSession.resolveConflicts(review: LinkedConflictReview, choices: Map<String, String>): Boolean = try {
  withState { state, external ->
    val local = FileLinkedTree(cache)
    if (state.baseline != review.base || local.snapshot() != review.local || external.snapshot() != review.remote) {
      throw LinkedConflictException()
    }
    val plan = LinkedConflictPlan(review.base, review.local, review.remote, choices)
    if (!plan.conflicts.all { choices[it] != null }) throw LinkedInvalidStateException()
    val resolution = LinkedConflictPublication(stateFile)
    // A fresh explicit review can replace a blocked journal; its originals remain in backups.
    resolution.supersede()
    resolution.prepare(plan, review, local, external)
    val merged = resolution.apply(local, external)
    save(state.copy(baseline = merged))
    resolution.finish()
    Pair(state.copy(baseline = merged), true)
  }
} catch (_: LinkedConflictException) {
  false
}

private fun conflictPreview(tree: LinkedTree, path: String): LinkedConflictVersion {
  val fingerprint = tree.fingerprint(path) ?: return LinkedConflictVersion("deleted", "", false)
  if (fingerprint == LINKED_DIRECTORY) return LinkedConflictVersion("binary", "", false)
  val data = tree.read(path)
  val text = utf8Text(data) ?: return LinkedConflictVersion("binary", "", false)
  val codePoints = text.codePointCount(0, text.length)
  if (codePoints <= PREVIEW_LIMIT) return LinkedConflictVersion("text", text, false)
  return LinkedConflictVersion("text", text.substring(0, text.offsetByCodePoints(0, PREVIEW_LIMIT)), true)
}

private fun utf8Text(data: ByteArray): String? {
  if (data.contains(0)) return null
  return try {
    Charsets.UTF_8.newDecoder()
      .onMalformedInput(CodingErrorAction.REPORT)
      .onUnmappableCharacter(CodingErrorAction.REPORT)
      .decode(ByteBuffer.wrap(data)).toString()
  } catch (_: CharacterCodingException) {
    null
  }
}

/**
 * A resolution is staged in full (with backups of both sides) and journaled before either side
 * changes, so a crash mid-way finishes on the next sync instead of leaving a half-applied choice.
 */
class LinkedConflictPublication(private val stateFile: File, private val now: () -> Long = System::currentTimeMillis) {
  private val journal = File(stateFile.path + ".resolution.json")
  internal val backups = File(stateFile.path.removeSuffix(".json") + ".resolutions")
  val pending: Boolean get() = journal.exists()

  fun prepare(plan: LinkedConflictPlan, review: LinkedConflictReview, local: LinkedTree, remote: LinkedTree) {
    if (pending) throw LinkedInvalidStateException()
    val identifier = UUID.randomUUID().toString()
    val directory = File(backups, identifier)
    val staged = FileLinkedTree(File(directory, "merged"))
    if (!staged.root.mkdirs()) throw LinkedInvalidStateException()
    backup(local, review.local, File(directory, "local"))
    backup(remote, review.remote, File(directory, "remote"))
    for (path in plan.merged.keys.sorted()) {
      val origin = plan.origins[path] ?: throw LinkedInvalidStateException()
      if (plan.merged[path] == LINKED_DIRECTORY) staged.createDirectory(path)
      else staged.write(path, (if (origin.remote) remote else local).read(origin.path))
    }
    if (staged.snapshot() != plan.merged) throw LinkedConflictException()
    val record = JSONObject().put("identifier", identifier).put("local", JSONObject(review.local))
      .put("remote", JSONObject(review.remote)).put("merged", JSONObject(plan.merged))
    writeAtomically(journal, record.toString())
  }

  fun apply(local: LinkedTree, remote: LinkedTree): Map<String, String> {
    val record = JSONObject(journal.readText())
    val identifier = validIdentifier(record.getString("identifier"))
    val merged = stringMap(record.getJSONObject("merged"))
    val source = FileLinkedTree(File(File(backups, identifier), "merged"))
    if (source.snapshot() != merged) throw LinkedInvalidStateException()
    val currentLocal = local.snapshot()
    val currentRemote = remote.snapshot()
    requireUnchanged(currentLocal, stringMap(record.getJSONObject("local")), merged)
    requireUnchanged(currentRemote, stringMap(record.getJSONObject("remote")), merged)
    remote.apply(merged, currentRemote, source)
    local.apply(merged, currentLocal, source)
    return merged
  }

  fun finish() {
    val identifier = validIdentifier(JSONObject(journal.readText()).getString("identifier"))
    // Cleanup is optional; a failed marker write must not fail an already saved resolution.
    runCatching {
      writeAtomically(File(File(backups, identifier), "completed.json"),
        JSONObject().put("version", 1).put("identifier", identifier).put("completedAt", now()).toString())
    }
    if (!journal.delete()) throw LinkedInvalidStateException()
    runCatching { pruneCompletedBackups() }
  }

  /** Keeps the three newest completed backups, and any from the last seven days. */
  fun pruneCompletedBackups(): Int {
    val active = if (pending) JSONObject(journal.readText()).optString("identifier") else null
    val completed = (backups.listFiles() ?: return 0).mapNotNull { completedAt(it)?.let { time -> it to time } }
      .sortedWith(compareByDescending<Pair<File, Long>> { it.second }.thenByDescending { it.first.name })
    var removed = 0
    for ((directory, completedAt) in completed.drop(3)) {
      if (directory.name == active || now() - completedAt <= 7 * 86_400_000L) continue
      if (directory.walkTopDown().any { java.nio.file.Files.isSymbolicLink(it.toPath()) }) continue
      if (directory.deleteRecursively()) removed += 1
    }
    return removed
  }

  private fun completedAt(directory: File): Long? = runCatching {
    validIdentifier(directory.name)
    val record = JSONObject(File(directory, "completed.json").readText())
    val time = record.getLong("completedAt")
    val contents = directory.list()?.toSet()
    val valid = record.getInt("version") == 1 && record.getString("identifier") == directory.name &&
      time <= now() && contents == setOf("local", "remote", "merged", "completed.json")
    if (valid) time else null
  }.getOrNull()

  fun supersede() {
    if (!pending) return
    val identifier = validIdentifier(JSONObject(journal.readText()).getString("identifier"))
    if (!journal.renameTo(File(File(backups, identifier), "superseded.json"))) throw LinkedInvalidStateException()
  }

  private fun backup(tree: LinkedTree, snapshot: Map<String, String>, to: File) {
    if (!to.mkdirs()) throw LinkedInvalidStateException()
    FileLinkedTree(to).apply(snapshot, emptyMap(), tree)
  }

  private fun requireUnchanged(current: Map<String, String>, before: Map<String, String>, after: Map<String, String>) {
    for (path in current.keys + before.keys + after.keys) {
      if (current[path] != before[path] && current[path] != after[path]) throw LinkedConflictException()
    }
  }
}

private fun validIdentifier(value: String): String {
  val parsed = runCatching { UUID.fromString(value) }.getOrNull() ?: throw LinkedInvalidStateException()
  if (parsed.toString() != value.lowercase()) throw LinkedInvalidStateException()
  return value
}

internal fun writeAtomically(target: File, text: String) {
  target.parentFile?.mkdirs()
  val staging = File(target.path + ".tmp")
  writeDurably(staging, text.toByteArray())
  if (!staging.renameTo(target)) throw LinkedInvalidStateException("notSaved")
}

/** Flushed to the device before the caller renames it into place, so a power cut never leaves it empty. */
internal fun writeDurably(file: File, data: ByteArray) {
  java.io.FileOutputStream(file).use { stream ->
    stream.write(data)
    stream.fd.sync()
  }
}
