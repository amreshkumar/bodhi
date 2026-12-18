package expo.modules.tolarialinkedfolders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LinkedSyncTest {
  @Test
  fun importWriteBackAndPullSurviveNewSession() = LinkedFixture().use { f ->
    f.write("notes/a.md", "---\ntype: Essay\n---\nOriginal", f.source)
    val session = f.connect()
    assertEquals("---\ntype: Essay\n---\nOriginal", f.read("notes/a.md", f.cache))
    f.write("notes/a.md", "---\ntype: Essay\n---\nEdited", f.cache)
    assertFalse(session.sync())
    assertEquals("---\ntype: Essay\n---\nEdited", f.read("notes/a.md", f.source))
    f.write("notes/a.md", "From another device", f.source)
    assertTrue(f.session().sync())
    assertEquals("From another device", f.read("notes/a.md", f.cache))
  }

  @Test
  fun noteAddedToAnEmptyFolderArrivesOnSync() = LinkedFixture().use { f ->
    val session = f.connect()
    assertEquals(emptyMap<String, String>(), FileLinkedTree(f.cache).snapshot())
    f.write("Hello.md", "# Hello", f.source)
    assertTrue(session.sync())
    assertEquals("# Hello", f.read("Hello.md", f.cache))
    assertFalse(session.sync())
  }

  @Test
  fun conflictPreservesBothVersionsAndUnrelatedFiles() = LinkedFixture().use { f ->
    f.write("note.md", "original", f.source)
    val session = f.connect()
    f.write("note.md", "local edit", f.cache)
    f.write("note.md", "external edit", f.source)
    f.write("unrelated.md", "pending", f.cache)
    assertThrows(LinkedConflictException::class.java) { session.sync() }
    assertEquals("local edit", f.read("note.md", f.cache))
    assertEquals("external edit", f.read("note.md", f.source))
    assertFalse(f.exists("unrelated.md", f.source))
    assertEquals(mapOf("linked" to true, "changed" to true, "conflict" to true), f.store.sync(f.cacheUri))
  }

  @Test
  fun renamesDeletionBinaryAndHiddenMetadataWithoutGit() = LinkedFixture().use { f ->
    f.write("folder/note.md", "original", f.source)
    f.write(".tolaria/config.json", "{}", f.source)
    f.write(".git/config", "untouched", f.source)
    f.write("node_modules/x.js", "skip", f.source)
    f.write("image.png", byteArrayOf(0, -1, 1, -2), f.source)
    val session = f.connect()
    assertTrue(File(f.cache, "folder").renameTo(File(f.cache, "renamed")))
    assertTrue(File(f.source, "image.png").delete())
    assertTrue(session.sync())
    assertEquals("original", f.read("renamed/note.md", f.source))
    assertFalse(f.exists("folder", f.source))
    assertEquals("{}", f.read(".tolaria/config.json", f.cache))
    assertEquals("untouched", f.read(".git/config", f.source))
    assertFalse(f.exists(".git", f.cache))
    assertFalse(f.exists("node_modules", f.cache))
    assertFalse(f.exists("image.png", f.cache))
    assertFalse(session.sync())
  }

  @Test
  fun missingFolderDoesNotDeleteTheOfflineCopy() = LinkedFixture().use { f ->
    f.write("note.md", "offline content", f.source)
    val session = f.connect()
    assertTrue(f.source.deleteRecursively())
    assertThrows(LinkedInvalidStateException::class.java) { session.sync() }
    assertEquals("offline content", f.read("note.md", f.cache))
  }

  @Test
  fun connectRefusesAnExistingCopyAndCleansUpAFailedOne() = LinkedFixture().use { f ->
    f.cache.mkdirs()
    assertThrows(LinkedInvalidStateException::class.java) { f.session().connect(f.source.path) }
    assertTrue(f.cache.delete())
    assertThrows(LinkedInvalidStateException::class.java) { f.session().connect(File(f.root, "missing").path) }
    assertFalse(f.cache.exists())
    assertFalse(f.session().isLinked)
  }

  @Test
  fun sameFolderFindsItsWorkingCopy() = LinkedFixture().use { f ->
    assertNull(f.store.workingCopyFor(f.source.path))
    f.connect()
    assertEquals("Local Vaults/local-1", f.store.workingCopyFor(f.source.path))
    assertNull(f.store.workingCopyFor(File(f.root, "other").path))
  }

  @Test
  fun unlinkedCopiesReportNotLinked() = LinkedFixture().use { f ->
    assertEquals(mapOf("linked" to false, "changed" to false, "conflict" to false), f.store.sync(f.cacheUri))
  }

  @Test
  fun workingCopyMustSitInLocalVaults() = LinkedFixture().use { f ->
    for (uri in listOf(
      File(f.documents, "Tolaria Vault").toURI().toString(),
      File(f.documents, "Local Vaults/../../escape").toURI().toString(),
      File(f.root, "elsewhere").toURI().toString(),
      "content://com.android.externalstorage.documents/tree/primary%3ANotes",
    )) {
      assertThrows(uri, LinkedInvalidStateException::class.java) { f.store.session(uri) }
    }
  }

  @Test
  fun aFolderThatSuddenlyListsNothingNeverEmptiesTheCopy() = LinkedFixture().use { f ->
    f.write("a.md", "keep", f.source)
    f.write("b/c.md", "keep too", f.source)
    val session = f.connect()
    f.source.listFiles()!!.forEach { it.deleteRecursively() }
    assertThrows(LinkedInvalidStateException::class.java) { session.sync() }
    assertEquals("keep", f.read("a.md", f.cache))
    assertEquals("keep too", f.read("b/c.md", f.cache))
  }

  @Test
  fun deletingANoteStillSyncsWhileOthersRemain() = LinkedFixture().use { f ->
    f.write("a.md", "a", f.source)
    f.write("b.md", "b", f.source)
    val session = f.connect()
    assertTrue(File(f.source, "a.md").delete())
    assertTrue(session.sync())
    assertFalse(f.exists("a.md", f.cache))
    assertEquals("b", f.read("b.md", f.cache))
  }
}
