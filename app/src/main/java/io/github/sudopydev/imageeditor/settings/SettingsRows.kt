package io.github.sudopydev.imageeditor.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.sudopydev.imageeditor.R
import io.github.sudopydev.imageeditor.ui.AppIconButton
import io.github.sudopydev.imageeditor.ui.ControlShape
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** A page with a title, a way back, and one narrow column. */
@Composable
fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Surface(Modifier.fillMaxSize()) {
    Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(Space.xs), verticalAlignment = Alignment.CenterVertically) {
            AppIconButton(R.drawable.ic_arrow_back, stringResource(R.string.back), onBack)
            Text(title, Modifier.padding(start = Space.s).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.widthIn(
                max = Size.contentMax
            ).verticalScroll(rememberScrollState()).padding(horizontal = Space.l).padding(bottom = Space.xl),
            verticalArrangement = Arrangement.Top,
            content = content
        )
    }
}

@Composable
fun SettingsGroup(title: String?, rows: @Composable ColumnScope.() -> Unit) = Column {
    if (title != null) {
        Text(
            title,
            Modifier.padding(start = Space.l, top = Space.l, bottom = Space.s).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall
        )
    }
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(Corner.card), MaterialTheme.colorScheme.surfaceContainer) {
        Column(content = rows)
    }
}

@Composable
fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    value: String? = null,
    @DrawableRes end: Int = R.drawable.ic_chevron_right,
    onClick: () -> Unit
) = ListItem(
    onClick = onClick,
    leadingContent = { Icon(painterResource(icon), contentDescription = null) },
    supportingContent = value?.let { { Text(it) } },
    trailingContent = { Icon(painterResource(end), contentDescription = null) },
    colors = settingsRowColors()
) { Text(title) }

/** The whole row is the switch, so it is easy to press and TalkBack reads one thing. */
@Composable
fun SettingsSwitch(@DrawableRes icon: Int, title: String, value: String, on: Boolean, onChange: (Boolean) -> Unit) = ListItem(
    checked = on,
    onCheckedChange = onChange,
    leadingContent = { Icon(painterResource(icon), contentDescription = null) },
    supportingContent = { Text(value) },
    trailingContent = { Switch(on, onCheckedChange = null) },
    colors = settingsRowColors()
) { Text(title) }

/** A row that opens a small menu with a few choices. */
@Composable
fun <T> SettingsChoice(@DrawableRes icon: Int, title: String, now: T, choices: List<Pair<T, String>>, onChoice: (T) -> Unit) = Box {
    var open by rememberSaveable { mutableStateOf(false) } // why: Compose state
    SettingsRow(icon, title, choices.firstOrNull { it.first == now }?.second) { open = true }
    DropdownMenu(open, onDismissRequest = { open = false }, shape = ControlShape) {
        choices.forEach { (choice, name) ->
            DropdownMenuItem(
                text = { Text(name) },
                onClick = {
                    open = false
                    onChoice(choice)
                },
                trailingIcon = if (choice ==
                    now
                ) {
                    { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.chosen)) }
                } else {
                    null
                }
            )
        }
    }
}

/** Without this, Material paints the whole row in the accent color when its switch is on. */
@Composable
private fun settingsRowColors() = ListItemDefaults.colors(
    containerColor = Color.Transparent,
    selectedContainerColor = Color.Transparent,
    selectedContentColor = MaterialTheme.colorScheme.onSurface,
    selectedLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant
)
