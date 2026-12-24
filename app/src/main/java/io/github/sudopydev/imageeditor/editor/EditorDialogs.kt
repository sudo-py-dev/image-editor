package io.github.sudopydev.imageeditor.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.files.FileType
import io.github.sudopydev.imageeditor.settings.Settings
import io.github.sudopydev.imageeditor.ui.AppButton
import io.github.sudopydev.imageeditor.ui.AppChip
import io.github.sudopydev.imageeditor.ui.AppTextField
import io.github.sudopydev.imageeditor.ui.SoftButton
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space
import java.text.NumberFormat

/** Closing it in any way keeps the text, so nothing typed is lost. */
@Composable
fun TextSheet(start: String, onText: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(start) } // why: Compose state
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val done = { onText(text.trim()) }
    Sheet(done) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.xl).padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.l)
        ) {
            AppTextField(text, { text = it }, stringResource(R.string.your_text), Modifier.fillMaxWidth().focusRequester(focus))
            AppButton(stringResource(R.string.done), done, Modifier.fillMaxWidth())
        }
    }
}

private val STICKERS = (
    "😀 😂 🥰 😍 😎 🤩 🥳 😜 🤔 😱 😭 😡 😴 🤗 😇 🤠 " +
        "👍 👎 👏 🙏 💪 👋 ✌️ 🤘 👀 💋 " +
        "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 💯 " +
        "🔥 ✨ ⭐ 🌟 ⚡ 💥 🎉 🎈 🎁 🎂 🏆 👑 💎 " +
        "🌸 🌹 🌻 🌴 🍀 🌈 ☀️ 🌙 ☁️ ❄️ 🌊 " +
        "🐶 🐱 🦊 🐻 🐼 🦁 🦋 🐝 🦄 " +
        "🍕 🍔 🍟 🍦 🍩 🍓 🍉 ☕ 🍷 " +
        "⚽ 🏀 🎮 🎵 📷 ✈️ 🚗 🏠 💡 📍 ✅ ❌ ❓ ❗"
    ).split(" ")

@Composable
fun StickerSheet(onDismiss: () -> Unit, onSticker: (String) -> Unit) = Sheet(onDismiss) {
    SheetTitle(R.string.stickers)
    LazyVerticalGrid(GridCells.Adaptive(Size.sticker), Modifier.heightIn(max = Size.stickerSheet).padding(horizontal = Space.m)) {
        items(STICKERS) { emoji ->
            Box(Modifier.size(Size.sticker).clickable { onSticker(emoji) }, contentAlignment = Alignment.Center) {
                Text(emoji, style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

/** The tools that are needed less often. Choosing one closes the sheet. */
@Composable
fun ToolSheet(title: Int, onDismiss: () -> Unit, tools: LazyGridScope.() -> Unit) = Sheet(onDismiss) {
    SheetTitle(title)
    val width = Size.toolWidth * LocalDensity.current.fontScale.coerceIn(1f, MOST_GROWTH)
    LazyVerticalGrid(
        GridCells.Adaptive(width),
        contentPadding = PaddingValues(start = Space.m, end = Space.m, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.m),
        content = tools
    )
}

private const val MOST_GROWTH = 1.5f

private val SIZES = listOf(null, 4096, 2048, 1080)

@Composable
fun SaveSheet(settings: Settings, onDismiss: () -> Unit, onSave: (SaveChoice, share: Boolean) -> Unit) = Sheet(onDismiss) {
    SaveChoices(settings, onSave)
}

@Composable
fun SaveChoices(settings: Settings, onSave: (SaveChoice, share: Boolean) -> Unit) {
    var type by rememberSaveable { mutableStateOf(settings.fileType) } // why: Compose state
    var longest by rememberSaveable { mutableStateOf<Int?>(null) } // why: Compose state
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.xl).padding(bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.s)
    ) {
        SheetTitle(R.string.save_copy, inset = false)
        Text(stringResource(R.string.original_is_safe), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.file_type), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            AppChip(stringResource(R.string.same_type), type == null, { type = null })
            FileType.entries.forEach { AppChip(it.name, type == it, { type = it }) }
        }
        Text(stringResource(R.string.longest_side), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            SIZES.forEach { size ->
                val name = size?.let { stringResource(R.string.pixels, NumberFormat.getIntegerInstance().format(it)) }
                AppChip(name ?: stringResource(R.string.full_size), longest == size, { longest = size })
            }
        }
        Row(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            val choice = SaveChoice(type, longest)
            SoftButton(stringResource(R.string.share), { onSave(choice, true) }, Modifier.weight(1f), R.drawable.ic_share)
            AppButton(stringResource(R.string.save), { onSave(choice, false) }, Modifier.weight(1f), R.drawable.ic_save)
        }
    }
}

@Composable
private fun SheetTitle(text: Int, inset: Boolean = true) = Text(
    stringResource(text),
    Modifier.padding(start = if (inset) Space.xl else Dp.Hairline, bottom = Space.s).semantics { heading() },
    style = MaterialTheme.typography.titleLarge
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    ModalBottomSheet(onDismiss, sheetState = state) { content() }
}
