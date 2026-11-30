package com.avinash.meadowfork.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

private const val KEY = "meadowfork.ecosystems"

private class DefaultsSaveStore : SaveStore {
    override fun read(): String = NSUserDefaults.standardUserDefaults.stringForKey(KEY).orEmpty()

    override fun write(text: String) = NSUserDefaults.standardUserDefaults.setObject(text, forKey = KEY)
}

@Composable
actual fun rememberSaveStore(): SaveStore = remember { DefaultsSaveStore() }
