package com.avinash.meadowfork

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import com.avinash.meadowfork.ui.SaveLibraryRepository
import com.avinash.meadowfork.ui.SavedScreen
import com.avinash.meadowfork.ui.Tone
import com.avinash.meadowfork.ui.rememberSaveStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private sealed interface Screen {
    data object Home : Screen
    data object Builder : Screen
    data object Presets : Screen
    data object Guided : Screen
    data object Lesson : Screen
    data object Saved : Screen
    data object Model : Screen
    class Loading : Screen
    class Sandbox(val session: SandboxSession) : Screen
}

@Composable
fun App(onDarkSurface: (Boolean) -> Unit = {}) {
    MeadowTheme {
        val store = rememberSaveStore()
        val repository = remember(store) { SaveLibraryRepository(store) }
        val scope = rememberCoroutineScope()
        val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
        val initialRead = remember(repository) { repository.load() }
        var library by remember(repository) { mutableStateOf(initialRead.getOrNull()) }
        var readFailed by remember(repository) { mutableStateOf(initialRead.isFailure) }
        val saves = library?.saves.orEmpty()
        var loadProblem by remember { mutableStateOf<String?>(null) }
        fun back() {
            if (stack.size > 1) stack.removeAt(stack.lastIndex)
        }
        fun store(change: (List<SavedWorld>) -> List<SavedWorld>): Result<Unit> {
            val result = repository.update(change)
            repository.library?.let {
                library = it
                readFailed = false
            }
            return result.map { }
        }
        fun retryRead() {
            repository.load().onSuccess {
                library = it
                readFailed = false
                loadProblem = null
            }.onFailure { readFailed = true }
        }
        fun open(session: SandboxSession) {
            stack += Screen.Sandbox(session)
        }
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = stack.size > 1,
            onBackCompleted = ::back,
        )

        val screen = stack.last()
        SideEffect {
            onDarkSurface(screen == Screen.Home || screen is Screen.Loading)
        }
        when (screen) {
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
                unreadable = library?.unreadable.orEmpty().size,
                problem = if (readFailed) {
                    "Saved worlds could not be read. Saving is paused to protect them. Try reading them again."
                } else loadProblem,
                onRetry = if (readFailed) ::retryRead else null,
                onBack = {
                    loadProblem = null
                    back()
                },
                onLoad = { save ->
                    loadProblem = null
                    val loading = Screen.Loading()
                    stack += loading
                    scope.launch {
                        val world = runCatching { withContext(Dispatchers.Default) { SaveCodec.restore(save) } }
                        coroutineContext.ensureActive()
                        if (stack.lastOrNull() !== loading) return@launch
                        back()
                        world.onSuccess { open(SandboxSession(save.config, initial = it, autoPlay = false)) }
                        world.onFailure { loadProblem = "\"${save.name}\" could not be replayed on this device." }
                    }
                },
                onDelete = { save ->
                    store { current -> current - save }.onSuccess { loadProblem = null }.onFailure {
                        loadProblem = "\"${save.name}\" could not be deleted. Try again."
                    }
                },
            )
            Screen.Model -> ModelInfoScreen(onBack = ::back)
            is Screen.Loading -> Box(Modifier.fillMaxSize().background(Tone.Ink), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Tone.Sun)
            }
            is Screen.Sandbox -> SandboxScreen(
                session = screen.session,
                onExit = ::back,
                onSave = { saved ->
                    store { current -> current.filter { it.name != saved.name } + saved }.recoverCatching {
                        error(
                            if (readFailed) {
                                "Saved worlds could not be read. Tap Save again to retry without leaving this world."
                            } else {
                                "The save could not be written to this device. Try again."
                            },
                        )
                    }
                },
                onModel = { stack += Screen.Model },
            )
        }
    }
}
