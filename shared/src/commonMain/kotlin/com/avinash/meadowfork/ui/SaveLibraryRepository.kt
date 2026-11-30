package com.avinash.meadowfork.ui

import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SaveLibrary
import com.avinash.meadowfork.ecology.SavedWorld

internal class SaveLibraryRepository(private val store: SaveStore) {
    var library: SaveLibrary? = null
        private set

    fun load(): Result<SaveLibrary> {
        val result = runCatching { SaveCodec.read(store.read()) }
        library = result.getOrNull()
        return result
    }

    fun write(saves: List<SavedWorld>): Result<SaveLibrary> {
        val current = library ?: return Result.failure(
            IllegalStateException("Saved worlds must be read successfully before they can be changed."),
        )
        return runCatching {
            val updated = SaveLibrary(saves.toList(), current.unreadable)
            store.write(SaveCodec.encode(updated.saves, updated.unreadable))
            library = updated
            updated
        }
    }

    fun update(change: (List<SavedWorld>) -> List<SavedWorld>): Result<SaveLibrary> = runCatching {
        val current = library ?: load().getOrThrow()
        write(change(current.saves)).getOrThrow()
    }
}
