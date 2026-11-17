package com.avinash.meadowfork.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

private class FileSaveStore(private val file: File) : SaveStore {
    override fun read(): String = if (file.exists()) file.readText() else ""

    override fun write(text: String) = file.writeText(text)
}

@Composable
actual fun rememberSaveStore(): SaveStore {
    val directory = LocalContext.current.applicationContext.filesDir
    return remember { FileSaveStore(File(directory, "ecosystems.txt")) }
}
