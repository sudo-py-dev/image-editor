package io.github.sudopydev.imageeditor.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import io.github.sudopydev.imageeditor.ui.theme.Corner
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

val ControlShape = RoundedCornerShape(Corner.control)
val SmallShape = RoundedCornerShape(Corner.small)

@Composable
fun AppButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true) =
    Button(onClick, modifier, enabled = enabled, shape = ControlShape, contentPadding = paddingFor(icon)) { ButtonContent(text, icon) }

@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, enabled: Boolean = true) =
    FilledTonalButton(onClick, modifier, enabled = enabled, shape = ControlShape, contentPadding = paddingFor(icon)) {
        ButtonContent(text, icon)
    }

/** An icon takes room from the text, so the edges give some back. */
private fun paddingFor(icon: Int?) = if (icon == null) ButtonDefaults.ContentPadding else PaddingValues(Space.m, Space.s)

@Composable
private fun ButtonContent(text: String, icon: Int?) {
    if (icon != null) Icon(painterResource(icon), contentDescription = null, Modifier.padding(end = Space.s).size(Size.icon))
    OneLine(text, Modifier.padding(vertical = Space.xs))
}

/** One line that gets smaller when there is no room, so very large text never breaks a word. */
@Composable
fun OneLine(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current) =
    Text(text, modifier, style = style, softWrap = false, maxLines = 1, autoSize = TextAutoSize.StepBased(7.sp, style.fontSize))

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    TextButton(onClick, modifier, shape = ControlShape) { Text(text) }

@Composable
fun AppChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    FilterChip(selected, onClick, { Text(text) }, modifier, shape = ControlShape)

@Composable
fun AppIconButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    IconButton(onClick, modifier, enabled) { Icon(painterResource(icon), label) }

@Composable
fun AppTextField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 4) =
    OutlinedTextField(value, onChange, modifier, label = { Text(label) }, maxLines = lines, shape = ControlShape)
