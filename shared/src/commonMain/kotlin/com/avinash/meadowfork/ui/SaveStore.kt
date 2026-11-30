package com.avinash.meadowfork.ui

import androidx.compose.runtime.Composable

interface SaveStore {
    fun read(): String

    fun write(text: String)
}

@Composable
expect fun rememberSaveStore(): SaveStore
