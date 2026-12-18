package expo.modules.tolarialinkedfolders

import org.json.JSONObject
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** One sync, review or resolution at a time across every linked vault. */
internal val linkedFolderLock = ReentrantLock()

/** [workingCopy] is the copy's path below the app's documents, for finding a folder's vault again. */
data class LinkedState(val folder: String, val workingCopy: String, val baseline: Map<String, String>) {
  fun json(): String = JSONObject().put("version", 1).put("folder", folder).put("workingCopy", workingCopy)
    .put("baseline", JSONObject(baseline)).toString()

  companion object {
    fun parse(text: String): LinkedState {
      val json = JSONObject(text)
      if (json.optInt("version") != 1) throw LinkedInvalidStateException()
      return LinkedState(json.getString("folder"), json.getString("workingCopy"), stringMap(json.getJSONObject("baseline")))
    }
  }
}

fun stringMap(json: JSONObject): Map<String, String> = json.keys().asSequence().associateWith { json.getString(it) }

/**
 * A working copy linked to a folder the user picked. The baseline is the tree both sides last
 * agreed on; it only advances once both sides hold the merged tree, so an interrupted pass is
 * retried safely (entries already equal on both sides converge).
 */
class LinkedSession(
  val cache: File,
  private val workingCopy: String,
  val stateFile: File,
  private val openFolder: (String) -> LinkedTree,
) {
  val isLinked: Boolean get() = stateFile.exists()

  val folder: String? get() = if (isLinked) LinkedState.parse(stateFile.readText()).folder else null

  fun connect(folder: String) = linkedFolderLock.withLock {
    if (isLinked || cache.exists()) throw LinkedInvalidStateException()
    val external = openFolder(folder)
    val entries = external.snapshot()
    if (!cache.mkdirs()) throw LinkedInvalidStateException()
    try {
      FileLinkedTree(cache).apply(entries, emptyMap(), external)
      save(LinkedState(folder, workingCopy, entries))
    } catch (failure: Exception) {
      // Nothing was registered yet: leave no half-copied working copy behind.
      cache.deleteRecursively()
      throw failure
    }
  }

  /** True only when incoming changes modified the app's working copy. */
  fun sync(): Boolean = withState { state, external ->
    val local = FileLinkedTree(cache)
    val before = local.snapshot()
    val publication = LinkedConflictPublication(stateFile)
    if (publication.pending) {
      val merged = publication.apply(local, external)
      save(state.copy(baseline = merged))
      publication.finish()
      return@withState Pair(state.copy(baseline = merged), before != merged)
    }
    val remote = external.snapshot()
    // A folder that suddenly lists nothing is far likelier a provider fault than every note
    // deleted elsewhere: never let it empty the working copy.
    if (remote.isEmpty() && state.baseline.isNotEmpty()) throw LinkedInvalidStateException("folderEmptied")
    val merged = LinkedPlan.merge(state.baseline, before, remote)
    // Keep the old baseline until BOTH sides finish so a crash is retryable.
    external.apply(merged, remote, local)
    local.apply(merged, before, external)
    Pair(state.copy(baseline = merged), before != merged)
  }

  internal fun <T> withState(action: (LinkedState, LinkedTree) -> Pair<LinkedState, T>): T = linkedFolderLock.withLock {
    val state = LinkedState.parse(stateFile.readText())
    val (next, result) = action(state, openFolder(state.folder))
    save(next)
    result
  }

  internal fun save(state: LinkedState) = writeAtomically(stateFile, state.json())
}
