package io.github.sudopydev.imageeditor.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import io.github.sudopydev.imageeditor.ui.theme.Size
import io.github.sudopydev.imageeditor.ui.theme.Space

/** One thing to say, and one button that helps. */
@Composable
fun Message(@DrawableRes icon: Int, text: String, action: String, onAction: () -> Unit) = Column(
    Modifier.fillMaxSize().padding(Space.xl),
    verticalArrangement = Arrangement.spacedBy(Space.l, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.touchMin), tint = MaterialTheme.colorScheme.primary)
    Text(text, textAlign = TextAlign.Center)
    AppButton(action, onAction)
}
