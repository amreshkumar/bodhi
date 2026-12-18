package expo.modules.tolarialinkedfolders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LinkedPlanTest {
  @Test
  fun mergesIndependentChangesAndDeletions() {
    val base = mapOf("edited.md" to "old", "removed.md" to "old", "incoming.md" to "old")
    val local = mapOf("edited.md" to "local", "incoming.md" to "old")
    val external = mapOf("edited.md" to "old", "removed.md" to "old", "incoming.md" to "external")
    assertEquals(mapOf("edited.md" to "local", "incoming.md" to "external"), LinkedPlan.merge(base, local, external))
  }

  @Test
  fun rejectsConflictingEditsAndDeleteVersusEdit() {
    assertThrows(LinkedConflictException::class.java) { LinkedPlan.merge(mapOf("a" to "old"), mapOf("a" to "left"), mapOf("a" to "right")) }
    assertThrows(LinkedConflictException::class.java) { LinkedPlan.merge(mapOf("a" to "old"), emptyMap(), mapOf("a" to "right")) }
    assertThrows(LinkedConflictException::class.java) { LinkedPlan.merge(emptyMap(), mapOf("a" to "left"), mapOf("a" to "right")) }
  }

  @Test
  fun deletedDirectoryCannotEraseNewOrEditedChildren() {
    val base = mapOf("folder" to LINKED_DIRECTORY, "folder/note.md" to "old")
    val changed = mapOf("folder" to LINKED_DIRECTORY, "folder/note.md" to "new")
    assertThrows(LinkedConflictException::class.java) { LinkedPlan.merge(base, changed, emptyMap()) }
    assertThrows(LinkedConflictException::class.java) { LinkedPlan.merge(mapOf("folder" to LINKED_DIRECTORY), emptyMap(), changed) }
  }

  @Test
  fun alreadyAppliedChangesConvergeAfterInterruptedSync() {
    assertEquals(mapOf("a" to "new"), LinkedPlan.merge(mapOf("a" to "old"), mapOf("a" to "new"), mapOf("a" to "new")))
  }

  @Test
  fun conflictChoicesKeepLocalRemoteOrBoth() {
    val base = mapOf("note.md" to "old", "same.md" to "x")
    val local = mapOf("note.md" to "left", "same.md" to "x")
    val remote = mapOf("note.md" to "right", "same.md" to "x")
    assertEquals(listOf("note.md"), LinkedConflictPlan(base, local, remote).conflicts)
    assertEquals("left", LinkedConflictPlan(base, local, remote, mapOf("note.md" to "local")).merged["note.md"])
    assertEquals("right", LinkedConflictPlan(base, local, remote, mapOf("note.md" to "remote")).merged["note.md"])
    val both = LinkedConflictPlan(base, local, remote, mapOf("note.md" to "both")).merged
    assertEquals(mapOf("note.md" to "left", "note (conflict 1).md" to "right", "same.md" to "x"), both)
  }

  @Test
  fun bothSidesAddingFilesToOneFolderMergeInsideIt() {
    val local = mapOf("f" to LINKED_DIRECTORY, "f/a.md" to "a")
    val remote = mapOf("f" to LINKED_DIRECTORY, "f/b.md" to "b")
    val plan = LinkedConflictPlan(emptyMap(), local, remote)
    assertEquals(emptyList<String>(), plan.conflicts)
    assertEquals(mapOf("f" to LINKED_DIRECTORY, "f/a.md" to "a", "f/b.md" to "b"), plan.merged)
  }

  @Test
  fun unknownChoiceIsRejected() {
    assertThrows(LinkedInvalidStateException::class.java) {
      LinkedConflictPlan(mapOf("a" to "o"), mapOf("a" to "l"), mapOf("a" to "r"), mapOf("a" to "mine"))
    }
  }
}
