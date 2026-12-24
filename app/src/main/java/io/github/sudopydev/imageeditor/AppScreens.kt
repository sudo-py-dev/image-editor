package io.github.sudopydev.imageeditor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.sudopydev.imageeditor.collage.CollageDraft
import io.github.sudopydev.imageeditor.collage.CollageEvents
import io.github.sudopydev.imageeditor.collage.CollageScreen
import io.github.sudopydev.imageeditor.collage.CollageViewModel
import io.github.sudopydev.imageeditor.collage.MOST_PHOTOS
import io.github.sudopydev.imageeditor.crash.copyReport
import io.github.sudopydev.imageeditor.crash.openLink
import io.github.sudopydev.imageeditor.crash.openReport
import io.github.sudopydev.imageeditor.home.HomeEvents
import io.github.sudopydev.imageeditor.home.HomeScreen
import io.github.sudopydev.imageeditor.home.HomeViewModel
import io.github.sudopydev.imageeditor.settings.AboutScreen
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.settings.SettingsScreen
import io.github.sudopydev.imageeditor.settings.languageNow
import io.github.sudopydev.imageeditor.settings.setPhoneLanguage

private const val HOME = "home"
private const val COLLAGE = "collage"
private const val SETTINGS = "settings"
private const val ABOUT = "about"
private const val EDIT = "edit:"

/** Which screen is open. It is kept as plain text, so it is still open after the phone closed the app. */
@Composable
fun AppScreens(app: ImageEditorApp, settings: Settings, shared: List<Uri>, onSharedOpened: () -> Unit) {
    var screen by rememberSaveable { mutableStateOf(HOME) } // why: Compose state
    var collageLeft by rememberSaveable { mutableStateOf(false) } // why: Compose state, the offer to undo is not over yet
    val home = viewModel<HomeViewModel>(factory = viewModelFactory { initializer { HomeViewModel(app.store, app.crashLog, app::read) } })
    val state by home.state.collectAsStateWithLifecycle()

    LaunchedEffect(shared) {
        if (shared.size == 1) home.open(shared.first())
        if (shared.size > 1) screen = COLLAGE
        if (shared.size <= 1) onSharedOpened()
    }
    LaunchedEffect(state.ready) {
        state.ready?.let {
            screen = EDIT + it
            home.opened(it)
        }
    }
    LaunchedEffect(screen) { if (screen == HOME) home.watch() }
    val back = {
        collageLeft = collageLeft || screen == COLLAGE
        screen = if (screen == ABOUT) SETTINGS else HOME
    }
    BackHandler(screen != HOME, back)

    when {
        screen == COLLAGE -> CollageRoute(app, shared, onSharedOpened, onMade = { screen = EDIT + it }, onBack = back)

        screen == SETTINGS -> SettingsRoute(app, settings, onAbout = { screen = ABOUT }, onBack = { screen = HOME })

        screen == ABOUT -> {
            val context = LocalContext.current
            val report = remember { app.crashLog.last() }
            AboutScreen(report, context::openLink, context::copyReport, context::openReport) { screen = SETTINGS }
        }

        screen.startsWith(EDIT) -> {
            val id = screen.removePrefix(EDIT)
            EditorRoute(app, id, settings, state.recent?.find { it.id == id }?.picture) { screen = HOME }
        }

        else -> {
            val snackbar = remember { SnackbarHostState() }
            val undo = { screen = COLLAGE }
            if (collageLeft) CollageLeft(app.collageDraft, snackbar, undo) { collageLeft = false }
            HomeRoute(home, snackbar, onSettings = { screen = SETTINGS }, onCollage = { screen = COLLAGE }, onEdit = { screen = EDIT + it })
        }
    }
}

@Composable
private fun CollageLeft(draft: CollageDraft, snackbar: SnackbarHostState, onUndo: () -> Unit, onOver: () -> Unit) {
    val closed = stringResource(R.string.collage_closed)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(draft) {
        if (draft.exists()) {
            val answer = snackbar.showSnackbar(closed, undo, duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) onUndo() else draft.clear()
        }
        onOver()
    }
}

@Composable
private fun HomeRoute(
    home: HomeViewModel,
    snackbar: SnackbarHostState,
    onSettings: () -> Unit,
    onCollage: () -> Unit,
    onEdit: (String) -> Unit
) {
    val state by home.state.collectAsStateWithLifecycle()
    val pick = rememberPhotoPicker { home.open(it) }
    val camera = rememberCamera(onPhoto = home::open, onNoCamera = { home.tell(R.string.no_camera) })
    val deleted = stringResource(R.string.edit_deleted)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(state.deleted) {
        val id = state.deleted ?: return@LaunchedEffect
        val answer = snackbar.showSnackbar(deleted, undo, duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) home.undoDelete(id) else home.deleteForGood()
    }
    ShowMessage(state.message, snackbar, home::messageShown)
    HomeScreen(state, snackbar, HomeEvents(pick, camera, onCollage, onSettings, onEdit) { home.delete(it) })
}

@Composable
private fun SettingsRoute(app: ImageEditorApp, settings: Settings, onAbout: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    SettingsScreen(
        settings,
        languageNow(context, settings),
        onChange = app.settings::change,
        onLanguage = { language ->
            app.settings.change { it.copy(language = language) }
            setPhoneLanguage(context, language)
            if (android.os.Build.VERSION.SDK_INT < 33) activity?.recreate()
        },
        onLink = context::openLink,
        onAbout = onAbout,
        onBack = onBack
    )
}

@Composable
private fun CollageRoute(app: ImageEditorApp, shared: List<Uri>, onSharedOpened: () -> Unit, onMade: (String) -> Unit, onBack: () -> Unit) =
    OwnModels {
        val model = viewModel<CollageViewModel>(
            factory = viewModelFactory {
                initializer { CollageViewModel(app.store, app.crashLog, app.collageDraft, app.cacheDir, app::read) }
            }
        )
        val state by model.state.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val pick = rememberLauncherForActivityResult(PickMultipleVisualMedia(MOST_PHOTOS)) { if (it.isNotEmpty()) model.add(it) }
        LaunchedEffect(shared) {
            if (shared.isNotEmpty()) model.add(shared)
            onSharedOpened()
        }
        LaunchedEffect(state.made) { state.made?.let(onMade) }
        ShowMessage(state.message, snackbar, model::messageShown)
        val events = CollageEvents(
            onAdd = { pick.launch(PickVisualMediaRequest(ImageOnly)) },
            onRemove = model::removeSelected,
            onPress = model::press,
            onChange = model::change,
            onMixer = model::mix,
            onMake = { model.make() },
            onBack = onBack
        )
        CollageScreen(state, snackbar, events)
    }

@Composable
fun ShowMessage(message: Int?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    val text = message?.let { stringResource(it) }
    LaunchedEffect(text) {
        if (text != null) {
            snackbar.showSnackbar(text)
            onShown()
        }
    }
}
