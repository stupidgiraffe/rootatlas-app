@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.vythera.modex.ui.theme.GlassShape
import com.vythera.modex.ui.theme.PillShape
import com.vythera.modex.ui.theme.glass
import com.vythera.modex.ui.theme.glassSkin

/**
 * The app's one search control, and under Glass one of the three panes.
 *
 * It qualifies because it floats: on Browse it stays pinned while the catalogue
 * scrolls underneath it. A search field that scrolled away with the content
 * would have no business being glass at all.
 *
 * What it samples is the ambient ground rather than the rows passing behind it.
 * The field is drawn inside the screen, and a pane cannot sample a layer it is
 * part of without recursing forever — only the navigation bar, which the shell
 * draws outside the content, gets to blur the catalogue itself.
 *
 * Built on BasicTextField so the pane, the height and the leading icon stay
 * identical whether it is live (Browse) or a tappable stand-in (Home) — a Home
 * search box that looked subtly different from the real one would read as a
 * different feature.
 */
@Composable
fun ModexSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search modules, authors, packages",
    focusRequester: FocusRequester? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .searchSurface()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier),
                singleLine = true,
                textStyle = LocalTextStyle.current.merge(
                    MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        onSubmit(value)
                        keyboard?.hide()
                    },
                ),
            )
        }

        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Clear search",
                modifier = Modifier
                    .size(32.dp)
                    .clip(PillShape)
                    .clickable { onValueChange("") }
                    .padding(6.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Non-editable twin of [ModexSearchField], for Home. Tapping opens Browse. */
@Composable
fun SearchEntryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search modules, authors, packages",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .searchSurface()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * The field's container, per skin.
 *
 * Glass makes it a pane. Expressive makes it a tonal pill on
 * surfaceContainerHigh — the original treatment, chosen because search is the
 * primary way into a catalogue this size and should read as the loudest thing on
 * the screen rather than as one form field among several.
 */
@Composable
private fun Modifier.searchSurface(): Modifier =
    if (glassSkin) {
        glass(GlassShape, strong = true)
    } else {
        clip(PillShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
