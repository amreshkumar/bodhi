package expo.modules.tolarialinkedfolders

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LinkedConflictTest {
  private fun conflicted(f: LinkedFixture): LinkedSession {
    f.write("note.md", "original", f.source)
    f.write("other.md", "same", f.source)
    val session = f.connect()
    f.write("note.md", "local edit", f.cache)
    f.write("note.md", "external edit", f.source)
    return session
  }

  @Test
  fun reviewShowsBothVersionsAsText() = LinkedFixture().use { f ->
    val review = JSONObject(conflicted(f).reviewConflicts().json())
    val file = review.getJSONArray("files").getJSONObject(0)
    assertEquals("note.md", file.getString("path"))
    assertEquals("local edit", file.getJSONObject("local").getString("text"))
    assertEquals("external edit", file.getJSONObject("remote").getString("text"))
    assertEquals("text", file.getJSONObject("remote").getString("kind"))
  }

  @Test
  fun keepingBothWritesTheFolderVersionBesideTheNote() = LinkedFixture().use { f ->
    val session = conflicted(f)
    val review = LinkedConflictReview.parse(session.reviewConflicts().json())
    assertTrue(session.resolveConflicts(review, mapOf("note.md" to "both")))
    for (side in listOf(f.cache, f.source)) {
      assertEquals("local edit", f.read("note.md", side))
      assertEquals("external edit", f.read("note (conflict 1).md", side))
    }
    assertFalse(session.sync())
    assertFalse(LinkedConflictPublication(session.stateFile).pending)
  }

  @Test
  fun choosingTheFolderVersionReplacesTheAppVersion() = LinkedFixture().use { f ->
    val session = conflicted(f)
    val review = LinkedConflictReview.parse(session.reviewConflicts().json())
    assertTrue(session.resolveConflicts(review, mapOf("note.md" to "remote")))
    assertEquals("external edit", f.read("note.md", f.cache))
    assertEquals("external edit", f.read("note.md", f.source))
  }

  @Test
  fun aChangeAfterTheReviewMakesItStale() = LinkedFixture().use { f ->
    val session = conflicted(f)
    val review = LinkedConflictReview.parse(session.reviewConflicts().json())
    f.write("other.md", "changed meanwhile", f.source)
    assertFalse(session.resolveConflicts(review, mapOf("note.md" to "local")))
    assertEquals("external edit", f.read("note.md", f.source))
  }

  @Test
  fun aJournaledResolutionFinishesOnTheNextSync() = LinkedFixture().use { f ->
    val session = conflicted(f)
    val review = LinkedConflictReview.parse(session.reviewConflicts().json())
    // Stage the resolution as resolveConflicts does, then "crash" before applying it.
    val plan = LinkedConflictPlan(review.base, review.local, review.remote, mapOf("note.md" to "local"))
    LinkedConflictPublication(session.stateFile).prepare(plan, review, FileLinkedTree(f.cache), FileLinkedTree(f.source))
    assertTrue(LinkedConflictPublication(session.stateFile).pending)
    session.sync()
    assertEquals("local edit", f.read("note.md", f.source))
    assertFalse(LinkedConflictPublication(session.stateFile).pending)
    assertFalse(session.sync())
  }

  @Test
  fun oldCompletedBackupsArePrunedButTheNewestThreeStay() = LinkedFixture().use { f ->
    var clock = 0L
    val session = conflicted(f)
    val publication = LinkedConflictPublication(session.stateFile) { clock }
    repeat(5) { round ->
      clock = round * 10L * 86_400_000L
      val review = LinkedConflictReview.parse(session.reviewConflicts().json())
      val plan = LinkedConflictPlan(review.base, review.local, review.remote, mapOf("note.md" to "local"))
      publication.prepare(plan, review, FileLinkedTree(f.cache), FileLinkedTree(f.source))
      publication.apply(FileLinkedTree(f.cache), FileLinkedTree(f.source)).also { session.save(LinkedState(f.source.path, "Local Vaults/local-1", it)) }
      publication.finish()
      f.write("note.md", "local $round", f.cache)
      f.write("note.md", "external $round", f.source)
    }
    assertEquals(3, publication.backups.listFiles()!!.size)
  }

  @Test
  fun binaryAndDeletedVersionsAreLabelled() = LinkedFixture().use { f ->
    f.write("pic.bin", "a", f.source)
    val session = f.connect()
    f.write("pic.bin", byteArrayOf(0, 1, 2), f.cache)
    assertTrue(File(f.source, "pic.bin").delete())
    val file = JSONObject(session.reviewConflicts().json()).getJSONArray("files").getJSONObject(0)
    assertEquals("binary", file.getJSONObject("local").getString("kind"))
    assertEquals("deleted", file.getJSONObject("remote").getString("kind"))
  }
}
