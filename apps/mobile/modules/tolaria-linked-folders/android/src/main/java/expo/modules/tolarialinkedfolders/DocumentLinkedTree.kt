package expo.modules.tolarialinkedfolders

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document

/**
 * The folder the user picked, through the Storage Access Framework grant the picker persisted.
 * Every lookup asks the provider afresh: the folder is shared with other apps and sync tools.
 */
class DocumentLinkedTree(private val resolver: ContentResolver, private val treeUri: Uri) : LinkedTree {
  private data class Entry(val id: String, val name: String, val directory: Boolean)

  private val rootId: String = DocumentsContract.getTreeDocumentId(treeUri)

  override fun snapshot(): Map<String, String> {
    requireRootFolder()
    val result = HashMap<String, String>()
    collect(rootId, "", result)
    return result
  }

  private fun collect(folderId: String, prefix: String, result: MutableMap<String, String>) {
    for (entry in children(folderId)) {
      if (isSkippedLinkedName(entry.name) || !isPortableLinkedName(entry.name)) continue
      val path = prefix + entry.name
      if (entry.directory) {
        result[path] = LINKED_DIRECTORY
        collect(entry.id, "$path/", result)
      } else {
        result[path] = digest(entry.id)
      }
    }
  }

  override fun fingerprint(path: String): String? {
    val entry = locate(path) ?: return null
    return if (entry.directory) LINKED_DIRECTORY else digest(entry.id)
  }

  override fun read(path: String): ByteArray {
    val entry = locate(path)?.takeUnless { it.directory } ?: throw LinkedConflictException()
    val stream = resolver.openInputStream(documentUri(entry.id)) ?: throw LinkedInvalidStateException("unreadable")
    return stream.use { it.readBytes() }
  }

  override fun createDirectory(path: String) {
    create(path, Document.MIME_TYPE_DIR)
  }

  override fun write(path: String, data: ByteArray) {
    val id = locate(path)?.let { if (it.directory) throw LinkedConflictException() else it.id }
      ?: create(path, "application/octet-stream")
    // "wt" truncates; a provider that ignores it is caught by the read-back below.
    val stream = resolver.openOutputStream(documentUri(id), "wt") ?: throw LinkedInvalidStateException("unwritable")
    stream.use { it.write(data) }
    if (digest(id) != linkedDigest(data)) throw LinkedInvalidStateException("writeNotKept")
  }

  override fun remove(path: String) {
    val entry = locate(path) ?: throw LinkedConflictException()
    // Providers delete folders recursively: list again right before, so a file another app
    // just added is not taken with it.
    if (entry.directory && children(entry.id).isNotEmpty()) throw LinkedConflictException()
    if (!DocumentsContract.deleteDocument(resolver, documentUri(entry.id))) throw LinkedConflictException()
  }

  override fun isEmptyDirectory(path: String): Boolean {
    val entry = locate(path) ?: return false
    return entry.directory && children(entry.id).isEmpty()
  }

  private fun create(path: String, mimeType: String): String {
    val parts = requireLinkedPath(path)
    val parentId = parentId(parts) ?: throw LinkedConflictException()
    val name = parts.last()
    val created = DocumentsContract.createDocument(resolver, documentUri(parentId), mimeType, name)
      ?: throw LinkedInvalidStateException("notCreated")
    val id = DocumentsContract.getDocumentId(created)
    // Providers may rename ("note (1).md") or add an extension; never leave a differently named copy.
    if (children(parentId).none { it.id == id && it.name == name }) {
      DocumentsContract.deleteDocument(resolver, created)
      throw LinkedConflictException()
    }
    return id
  }

  private fun parentId(parts: List<String>): String? {
    if (parts.size == 1) return rootId
    val parent = locate(parts.dropLast(1).joinToString("/")) ?: return null
    return if (parent.directory) parent.id else null
  }

  private fun locate(path: String): Entry? {
    var folderId = rootId
    var found: Entry? = null
    for ((index, part) in requireLinkedPath(path).withIndex()) {
      found = children(folderId).firstOrNull { it.name == part } ?: return null
      if (index < path.count { it == '/' } && !found.directory) return null
      folderId = found.id
    }
    return found
  }

  private fun children(folderId: String): List<Entry> {
    val uri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
    val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
    val cursor = resolver.query(uri, columns, null, null, null) ?: throw LinkedInvalidStateException("folderUnavailable")
    return cursor.use {
      // A provider still fetching (cloud folders) lists only part of the folder: a missing entry
      // must never read as a deletion, so this pass stops and the next one tries again.
      if (it.extras?.getBoolean(DocumentsContract.EXTRA_LOADING) == true) throw LinkedInvalidStateException("folderLoading")
      val entries = ArrayList<Entry>()
      while (it.moveToNext()) {
        // A row without an id or name is a provider fault, never an absent file.
        val id = it.getString(0) ?: throw LinkedInvalidStateException("incompleteListing")
        val name = it.getString(1) ?: throw LinkedInvalidStateException("incompleteListing")
        entries.add(Entry(id, name, it.getString(2) == Document.MIME_TYPE_DIR))
      }
      if (entries.map { entry -> entry.name }.toSet().size != entries.size) throw LinkedInvalidStateException("duplicateNames")
      entries
    }
  }

  /** The picked folder itself must still be there and be a folder before any listing counts. */
  private fun requireRootFolder() {
    val columns = arrayOf(Document.COLUMN_MIME_TYPE)
    val cursor = resolver.query(documentUri(rootId), columns, null, null, null)
      ?: throw LinkedInvalidStateException("folderUnavailable")
    cursor.use {
      if (!it.moveToFirst() || it.getString(0) != Document.MIME_TYPE_DIR) throw LinkedInvalidStateException("folderUnavailable")
    }
  }

  private fun digest(id: String): String {
    val stream = resolver.openInputStream(documentUri(id)) ?: throw LinkedInvalidStateException("unreadable")
    return linkedDigest(stream)
  }

  private fun documentUri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
}
