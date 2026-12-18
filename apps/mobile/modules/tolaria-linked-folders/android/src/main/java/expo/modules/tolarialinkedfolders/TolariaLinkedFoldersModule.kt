package expo.modules.tolarialinkedfolders

import android.content.Context
import android.net.Uri
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/**
 * Android's linked folders: a vault's working copy stays in the app (fast, offline) and syncs
 * both ways with the folder the user picked. Same contract as the iOS TolariaWorkspaceAccess
 * linked-folder functions (ADR 0217), over a persisted Storage Access Framework grant.
 */
class TolariaLinkedFoldersModule : Module() {
  private val context: Context get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()

  private val store: LinkedFolderStore
    get() = LinkedFolderStore(context.filesDir, context.getDir("tolaria_linked_folders", Context.MODE_PRIVATE)) { folder ->
      DocumentLinkedTree(context.contentResolver, Uri.parse(folder))
    }

  override fun definition() = ModuleDefinition {
    Name("TolariaLinkedFolders")

    Function("isWorkspaceLinked") { uri: String ->
      runCatching { store.session(uri).isLinked }.getOrDefault(false)
    }

    // Documents-relative path of the copy already linked to this folder, if any.
    AsyncFunction("linkedWorkingCopy") { folder: String -> store.workingCopyFor(folder) }

    AsyncFunction("connectLinkedFolder") { folder: String, uri: String ->
      store.session(uri).connect(folder)
    }

    AsyncFunction("syncLinkedWorkspace") { uri: String -> store.sync(uri) }

    AsyncFunction("reviewLinkedConflicts") { uri: String -> store.session(uri).reviewConflicts().json() }

    AsyncFunction("resolveLinkedConflicts") { uri: String, review: String, choices: Map<String, String> ->
      store.session(uri).resolveConflicts(LinkedConflictReview.parse(review), choices)
    }
  }
}
