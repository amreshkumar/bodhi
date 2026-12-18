package expo.modules.tolarialinkedfolders

import java.io.File
import java.nio.file.Files

/** A disposable picked folder, app documents and link state, all under one temp directory. */
class LinkedFixture : AutoCloseable {
  val root: File = Files.createTempDirectory("linked").toFile()
  val source = File(root, "Picked").apply { mkdirs() }
  val documents = File(root, "files").apply { mkdirs() }
  val stateRoot = File(root, "state")
  val store = LinkedFolderStore(documents, stateRoot) { FileLinkedTree(File(it)) }
  val cacheUri: String = File(documents, "Local Vaults/local-1").toURI().toString()
  val cache = File(documents, "Local Vaults/local-1")

  init {
    File(documents, "Local Vaults").mkdirs()
  }

  fun session(): LinkedSession = store.session(cacheUri)

  fun connect(): LinkedSession = session().also { it.connect(source.path) }

  fun write(path: String, text: String, side: File) = write(path, text.toByteArray(), side)

  fun write(path: String, bytes: ByteArray, side: File) {
    val file = File(side, path)
    file.parentFile.mkdirs()
    file.writeBytes(bytes)
  }

  fun read(path: String, side: File): String = File(side, path).readText()

  fun exists(path: String, side: File): Boolean = File(side, path).exists()

  override fun close() {
    root.deleteRecursively()
  }
}
