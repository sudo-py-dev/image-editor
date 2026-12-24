package io.github.sudopydev.imageeditor.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.SoftButton
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Fade
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

class HomeEvents(
    val onPick: () -> Unit,
    val onCamera: () -> Unit,
    val onCollage: () -> Unit,
    val onSettings: () -> Unit,
    val onOpen: (String) -> Unit,
    val onDelete: (String) -> Unit
)

@Composable
fun HomeScreen(state: HomeState, snackbar: SnackbarHostState, events: HomeEvents) = Surface(Modifier.fillMaxSize()) {
    Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Size.contentMax).fillMaxSize()) {
            Row(Modifier.padding(start = Space.xl, end = Space.s, top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall
                )
                AppIconButton(R.drawable.ic_settings, stringResource(R.string.settings), events.onSettings)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.recent.isEmpty()) Welcome() else Recent(state.recent, events)
                if (state.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                AppButton(
                    stringResource(R.string.open_photo),
                    events.onPick,
                    Modifier.fillMaxWidth(),
                    R.drawable.ic_photo_library,
                    enabled = !state.busy
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    SoftButton(
                        stringResource(R.string.camera),
                        events.onCamera,
                        Modifier.weight(1f),
                        R.drawable.ic_photo_camera,
                        !state.busy
                    )
                    SoftButton(
                        stringResource(R.string.collage),
                        events.onCollage,
                        Modifier.weight(1f),
                        R.drawable.ic_grid_view,
                        !state.busy
                    )
                }
            }
        }
    }
}

@Composable
private fun Welcome() = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.xl),
    verticalArrangement = Arrangement.spacedBy(Space.l, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Image(painterResource(R.drawable.logo), contentDescription = null, Modifier.size(Size.logo).clip(RoundedCornerShape(Corner.card)))
    Text(stringResource(R.string.welcome), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(stringResource(R.string.welcome_more), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Recent(recent: List<RecentEdit>, events: HomeEvents) = Column {
    Text(
        stringResource(R.string.recent_edits),
        Modifier.padding(horizontal = Space.xl, vertical = Space.s).semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall
    )
    LazyVerticalGrid(
        GridCells.Adaptive(Size.card),
        Modifier.padding(horizontal = Space.l),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        items(recent, key = { it.id }) { RecentCard(it, events, Modifier.animateItem()) }
    }
}

@Composable
private fun RecentCard(edit: RecentEdit, events: HomeEvents, modifier: Modifier) = Box(
    modifier.aspectRatio(1f).clip(RoundedCornerShape(Corner.card)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClickLabel = stringResource(R.string.continue_editing)) { events.onOpen(edit.id) }
) {
    if (edit.picture != null) {
        Image(edit.picture.asImageBitmap(), stringResource(R.string.edited_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    Surface(
        Modifier.align(Alignment.TopEnd).padding(Space.xs),
        CircleShape,
        MaterialTheme.colorScheme.surface.copy(alpha = 1 - Fade.OFF / 2)
    ) {
        AppIconButton(R.drawable.ic_delete, stringResource(R.string.delete_edit), { events.onDelete(edit.id) })
    }
}
