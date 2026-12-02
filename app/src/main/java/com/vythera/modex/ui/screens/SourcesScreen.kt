@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceStatus
import com.vythera.modex.data.source.BuiltInSources
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.Masthead
import com.vythera.modex.ui.components.ModexOutlineAction
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.components.ThinProgress
import com.vythera.modex.ui.components.compact
import com.vythera.modex.ui.components.relativeAge
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.PillShape

/**
 * Where the catalogue comes from, and whether each one is working.
 *
 * Per-source status is the point: when a repo changes its schema or goes down,
 * this is the screen that says which one and why, instead of the catalogue just
 * quietly shrinking.
 */
@Composable
fun SourcesScreen(viewModel: ModexViewModel, onBack: () -> Unit) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val enabled by viewModel.enabledSourceIds.collectAsStateWithLifecycle()
    val custom by viewModel.customSources.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAdd by remember { mutableStateOf(false) }

    if (showAdd) {
        AddSourceDialog(
            onDismiss = { showAdd = false },
            onAdd = { name, url ->
                viewModel.addSource(name, url)
                showAdd = false
            },
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(top = 6.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(start = ScreenMargin - 10.dp)
                            .size(44.dp)
                            .clip(PillShape)
                            .clickable(onClick = onBack)
                            .padding(11.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.padding(horizontal = ScreenMargin)) {
                        Masthead(
                            title = "Sources",
                            standfirst = "${catalog.modules.size.compact()} modules from " +
                                "${enabled.size} enabled source${if (enabled.size == 1) "" else "s"}",
                        )
                        if (catalog.syncing) {
                            Spacer(Modifier.height(16.dp))
                            ThinProgress(catalog.progress)
                        }
                        Spacer(Modifier.height(28.dp))
                        SectionHeading("Built in")
                        Spacer(Modifier.height(4.dp))
                        Hairline()
                    }
                }
            }

            items(BuiltInSources.all, key = { it.id }) { descriptor ->
                SourceRow(
                    descriptor = descriptor,
                    status = catalog.statuses[descriptor.id],
                    cursor = catalog.cursors[descriptor.id],
                    enabled = descriptor.id in enabled,
                    onToggle = { viewModel.setSourceEnabled(descriptor.id, it) },
                    onOpen = {
                        descriptor.homepage?.let {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, it.toUri()))
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                )
            }

            if (custom.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = ScreenMargin)) {
                        Spacer(Modifier.height(32.dp))
                        SectionHeading("Your repositories")
                        Spacer(Modifier.height(4.dp))
                        Hairline()
                    }
                }
                items(custom, key = { it.id }) { descriptor ->
                    SourceRow(
                        descriptor = descriptor,
                        status = catalog.statuses[descriptor.id],
                        cursor = catalog.cursors[descriptor.id],
                        enabled = descriptor.id in enabled,
                        onToggle = { viewModel.setSourceEnabled(descriptor.id, it) },
                        onRemove = { viewModel.removeSource(descriptor.id) },
                        modifier = Modifier.padding(horizontal = ScreenMargin),
                    )
                }
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(32.dp))
                    ModexOutlineAction(
                        label = "Add an MMRL repository",
                        icon = Icons.Rounded.Add,
                        onClick = { showAdd = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Any repository publishing an MMRL-format modules.json works. Paste the raw " +
                            "JSON URL, not the web page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        StatusBarScrim()
    }
}

@Composable
private fun SourceRow(
    descriptor: SourceDescriptor,
    status: SourceStatus?,
    cursor: CrawlCursor?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        descriptor.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Eyebrow(descriptor.format.label, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = enabled, onCheckedChange = onToggle)
            }

            if (descriptor.blurb.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    descriptor.blurb,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // The status line is why this screen exists.
            Spacer(Modifier.height(8.dp))
            when {
                status?.lastError != null -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        null,
                        Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        status.lastError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                status != null && status.lastSyncAt > 0 -> Text(
                    buildString {
                        append(status.moduleCount.compact()).append(" modules")
                        append(" · synced ").append(relativeAge(status.lastSyncAt) ?: "just now")
                        // Only meaningful for the resumable crawlers; a repo
                        // that returns everything at once is never "partial".
                        if (cursor != null && BuiltInSources.isIncremental(descriptor.id)) {
                            append(if (cursor.complete) " · fully indexed" else " · still crawling")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                enabled -> Text(
                    "Not synced yet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if ((onOpen != null && descriptor.homepage != null) || onRemove != null) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onOpen != null && descriptor.homepage != null) {
                        TextAction(
                            "Visit",
                            onClick = onOpen,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (onRemove != null) {
                        TextAction(
                            "Remove",
                            onClick = onRemove,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        Hairline(strength = 0.7f)
    }
}

@Composable
private fun AddSourceDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add repository") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("modules.json URL") },
                    placeholder = { Text("https://…/json/modules.json") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, url) }, enabled = url.isNotBlank()) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
