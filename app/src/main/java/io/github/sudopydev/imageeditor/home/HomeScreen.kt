package io.github.sudopydev.imageeditor.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.ControlShape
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
                Page(state, events)
                if (state.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** The ways to start are on top, and everything scrolls together, so nothing is cut on a small or sideways screen. */
@Composable
private fun Page(state: HomeState, events: HomeEvents) = LazyVerticalGrid(
    GridCells.Adaptive(Size.card),
    contentPadding = PaddingValues(Space.l),
    horizontalArrangement = Arrangement.spacedBy(Space.m),
    verticalArrangement = Arrangement.spacedBy(Space.m)
) {
    val whole: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    item(span = whole) { OpenPhoto(!state.busy, events.onPick) }
    item(span = whole) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            val half = Modifier.weight(1f).heightIn(min = Size.rowMin)
            SoftButton(stringResource(R.string.camera), events.onCamera, half, R.drawable.ic_photo_camera, !state.busy)
            SoftButton(stringResource(R.string.collage), events.onCollage, half, R.drawable.ic_grid_view, !state.busy)
        }
    }
    val recent = state.recent ?: return@LazyVerticalGrid
    if (recent.isEmpty()) {
        item(span = whole) { Welcome() }
    } else {
        item(span = whole) {
            Text(
                stringResource(R.string.recent_edits),
                Modifier.padding(top = Space.m, start = Space.xs).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall
            )
        }
        items(recent, key = { it.id }) { RecentCard(it, events, Modifier.animateItem()) }
    }
}

/** What people came for, so it is the biggest thing on the screen. */
@Composable
private fun OpenPhoto(enabled: Boolean, onClick: () -> Unit) = Surface(
    onClick,
    Modifier.fillMaxWidth(),
    enabled,
    RoundedCornerShape(Corner.card),
    MaterialTheme.colorScheme.primary
) {
    Column(
        Modifier.heightIn(min = Size.hero).padding(Space.l),
        verticalArrangement = Arrangement.spacedBy(Space.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null, Modifier.size(Size.heroIcon))
        Text(stringResource(R.string.open_photo), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Welcome() = Column(
    Modifier.fillMaxWidth().padding(vertical = Space.xxl, horizontal = Space.l),
    verticalArrangement = Arrangement.spacedBy(Space.l),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Image(painterResource(R.drawable.logo), contentDescription = null, Modifier.size(Size.logo).clip(RoundedCornerShape(Corner.card)))
    Text(stringResource(R.string.welcome), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(stringResource(R.string.welcome_more), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun RecentCard(edit: RecentEdit, events: HomeEvents, modifier: Modifier) = Box(
    modifier.aspectRatio(1f).clip(RoundedCornerShape(Corner.card)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClickLabel = stringResource(R.string.continue_editing)) { events.onOpen(edit.id) }
) {
    AnimatedVisibility(edit.picture != null, enter = fadeIn(), exit = fadeOut()) {
        val picture = edit.picture ?: return@AnimatedVisibility
        val image = remember(picture) { picture.asImageBitmap() }
        Image(image, stringResource(R.string.edited_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    var open by remember { mutableStateOf(false) } // why: Compose state
    Box(Modifier.align(Alignment.TopEnd)) {
        IconButton({ open = true }) {
            val back = MaterialTheme.colorScheme.surface.copy(alpha = 1 - Fade.OFF / 2)
            Icon(
                painterResource(R.drawable.ic_more_vert),
                stringResource(R.string.more),
                Modifier.background(back, CircleShape).padding(Space.xs)
            )
        }
        DropdownMenu(open, { open = false }, shape = ControlShape) {
            DropdownMenuItem(
                { Text(stringResource(R.string.delete_edit)) },
                {
                    open = false
                    events.onDelete(edit.id)
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) }
            )
        }
    }
}
