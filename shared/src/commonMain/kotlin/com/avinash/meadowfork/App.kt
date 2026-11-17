package com.avinash.meadowfork

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SavedWorld
import com.avinash.meadowfork.ui.BuilderScreen
import com.avinash.meadowfork.ui.GuidedScreen
import com.avinash.meadowfork.ui.HomeScreen
import com.avinash.meadowfork.ui.LessonScreen
import com.avinash.meadowfork.ui.MeadowTheme
import com.avinash.meadowfork.ui.ModelInfoScreen
import com.avinash.meadowfork.ui.PresetsScreen
import com.avinash.meadowfork.ui.SandboxScreen
import com.avinash.meadowfork.ui.SandboxSession
import com.avinash.meadowfork.ui.SavedScreen
import com.avinash.meadowfork.ui.Tone
import com.avinash.meadowfork.ui.rememberSaveStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Home : Screen
    data object Builder : Screen
    data object Presets : Screen
    data object Guided : Screen
    data object Lesson : Screen
    data object Saved : Screen
    data object Model : Screen
    data object Loading : Screen
    class Sandbox(val session: SandboxSession) : Screen
}

@Composable
fun App() {
    MeadowTheme {
        val store = rememberSaveStore()
        val scope = rememberCoroutineScope()
        val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
        var saves by remember {
            mutableStateOf(runCatching { SaveCodec.decode(store.read()) }.getOrDefault(emptyList()))
        }
        fun back() {
            if (stack.size > 1) stack.removeAt(stack.lastIndex)
        }
        fun store(updated: List<SavedWorld>) {
            saves = updated
            store.write(SaveCodec.encode(updated))
        }
        fun open(session: SandboxSession) {
            stack += Screen.Sandbox(session)
        }
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = stack.size > 1,
            onBackCompleted = ::back,
        )

        when (val screen = stack.last()) {
            Screen.Home -> HomeScreen(
                savedCount = saves.size,
                onCreate = { stack += Screen.Builder },
                onPresets = { stack += Screen.Presets },
                onGuided = { stack += Screen.Guided },
                onSaved = { stack += Screen.Saved },
                onModel = { stack += Screen.Model },
            )
            Screen.Builder -> BuilderScreen(onBack = ::back) { config ->
                back()
                open(SandboxSession(config))
            }
            Screen.Presets -> PresetsScreen(onBack = ::back) { preset ->
                open(SandboxSession(preset.config, hint = preset.question))
            }
            Screen.Guided -> GuidedScreen(
                onBack = ::back,
                onLesson = { stack += Screen.Lesson },
                onSandbox = { guide ->
                    val preset = Presets.all.first { it.id == guide.presetId }
                    open(SandboxSession(preset.config, hint = guide.hint))
                },
            )
            Screen.Lesson -> LessonScreen(onBack = ::back)
            Screen.Saved -> SavedScreen(
                saves = saves,
                onBack = ::back,
                onLoad = { save ->
                    stack += Screen.Loading
                    scope.launch {
                        val world = runCatching { withContext(Dispatchers.Default) { SaveCodec.restore(save) } }
                        back()
                        world.onSuccess { open(SandboxSession(save.config, initial = it, autoPlay = false)) }
                    }
                },
                onDelete = { save -> store(saves - save) },
            )
            Screen.Model -> ModelInfoScreen(onBack = ::back)
            Screen.Loading -> Box(Modifier.fillMaxSize().background(Tone.Ink), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Tone.Sun)
            }
            is Screen.Sandbox -> SandboxScreen(
                session = screen.session,
                onExit = ::back,
                onSave = { saved -> store(saves.filter { it.name != saved.name } + saved) },
                onModel = { stack += Screen.Model },
            )
        }
    }
}
