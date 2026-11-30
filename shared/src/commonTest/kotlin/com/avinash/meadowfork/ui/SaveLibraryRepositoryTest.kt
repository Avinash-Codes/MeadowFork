package com.avinash.meadowfork.ui

import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SaveCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SaveLibraryRepositoryTest {
    private fun saved(name: String) = SaveCodec.capture(EcoEngine.create(Presets.all.first().config), name)

    @Test
    fun aReadFailureCannotTurnAnExistingLibraryIntoAnEmptyWrite() {
        val original = SaveCodec.encode(listOf(saved("original")))
        val store = FaultStore(original).also { it.failRead = true }
        val repository = SaveLibraryRepository(store)
        assertTrue(repository.load().isFailure)
        assertTrue(repository.write(listOf(saved("new"))).isFailure)
        assertNull(repository.library)
        assertEquals(0, store.writes)
        assertEquals(original, store.text)
    }

    @Test
    fun savingRetriesAFailedReadAndRetainsExistingAndUnreadableWorlds() {
        val unreadable = "meadowfork-ecosystem 99\nname=future"
        val original = SaveCodec.encode(listOf(saved("original")), listOf(unreadable))
        val store = FaultStore(original).also { it.failRead = true }
        val repository = SaveLibraryRepository(store)
        assertTrue(repository.load().isFailure)
        assertTrue(repository.update { it + saved("new") }.isFailure)
        assertEquals(original, store.text)
        store.failRead = false
        repository.update { it + saved("new") }.getOrThrow()
        val reopened = SaveCodec.read(store.text)
        assertEquals(listOf("original", "new"), reopened.saves.map { it.name })
        assertEquals(listOf(unreadable), reopened.unreadable)
    }

    @Test
    fun consecutiveDeletionsUseTheLatestLibraryWithoutAUiRefresh() {
        val first = saved("first")
        val second = saved("second")
        val store = FaultStore(SaveCodec.encode(listOf(first, second)))
        val repository = SaveLibraryRepository(store)
        val visible = repository.load().getOrThrow().saves
        val deleteFirst = { repository.update { current -> current - visible[0] } }
        val deleteSecond = { repository.update { current -> current - visible[1] } }
        deleteFirst().getOrThrow()
        deleteSecond().getOrThrow()
        assertTrue(repository.library!!.saves.isEmpty())
        assertTrue(SaveCodec.decode(store.text).isEmpty())
    }

    @Test
    fun consecutiveSavesDoNotReplaceAnEarlierUpdateWithAnOldSnapshot() {
        val store = FaultStore(SaveCodec.encode(listOf(saved("original"))))
        val repository = SaveLibraryRepository(store)
        repository.load().getOrThrow()
        val saveFirst = { repository.update { current -> current + saved("first") } }
        val saveSecond = { repository.update { current -> current + saved("second") } }
        saveFirst().getOrThrow()
        saveSecond().getOrThrow()
        assertEquals(listOf("original", "first", "second"), SaveCodec.decode(store.text).map { it.name })
    }

    @Test
    fun aFailedDeleteKeepsTheLoadedLibraryAndCanBeRetried() {
        val original = SaveCodec.encode(listOf(saved("original")))
        val store = FaultStore(original)
        val repository = SaveLibraryRepository(store)
        val loaded = repository.load().getOrThrow()
        store.failWrite = true
        assertTrue(repository.write(emptyList()).isFailure)
        assertSame(loaded, repository.library)
        assertEquals(original, store.text)
        store.failWrite = false
        repository.write(emptyList()).getOrThrow()
        assertTrue(repository.library!!.saves.isEmpty())
        assertTrue(SaveCodec.decode(store.text).isEmpty())
    }

    @Test
    fun aFailedRefreshDisablesWritesUntilTheLibraryCanBeReadAgain() {
        val original = SaveCodec.encode(listOf(saved("original")))
        val store = FaultStore(original)
        val repository = SaveLibraryRepository(store)
        repository.load().getOrThrow()
        store.failRead = true
        assertTrue(repository.load().isFailure)
        assertTrue(repository.write(emptyList()).isFailure)
        assertEquals(0, store.writes)
        assertEquals(original, store.text)
    }

    private class FaultStore(var text: String) : SaveStore {
        var failRead = false
        var failWrite = false
        var writes = 0

        override fun read(): String {
            check(!failRead) { "read failure" }
            return text
        }

        override fun write(text: String) {
            check(!failWrite) { "write failure" }
            writes++
            this.text = text
        }
    }
}
