@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.InstalledModule
import com.vythera.modex.data.model.UpdateFrequency
import com.vythera.modex.data.model.UpdateRecord
import com.vythera.modex.ui.NavBarClearance
import com.vythera.modex.ui.components.EmptyState
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.Masthead
import com.vythera.modex.ui.components.ModexButton
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.SegmentedControl
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.components.relativeAge
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.VersionStyle

/**
 * The update checker's face.
 *
 * Carries the schedule control itself rather than burying it in Settings: the
 * frequency is the feature, and it belongs next to the results it produces.
 */
@Composable
fun UpdatesScreen(
    viewModel: ModexViewModel,
    onOpenModule: (String) -> Unit,
) {
    val updates by viewModel.updates.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tracked by viewModel.trackedUids.collectAsStateWithLifecycle()
    val checking by viewModel.checking.collectAsStateWithLifecycle()
    val installed by viewModel.installed.collectAsStateWithLifecycle()
    val rootAvailable by viewModel.rootAvailable.collectAsStateWithLifecycle()
    val lastCheck by viewModel.lastCheckAt.collectAsStateWithLifecycle()
    val installState by viewModel.install.collectAsStateWithLifecycle()
    val manager = installState.manager

    // Probe for root once when the screen first appears, so the note below can
    // tell the truth without the user pressing anything.
    LaunchedEffect(Unit) {
        if (rootAvailable == null) {
            viewModel.refreshInstalled()
            viewModel.detectRootManager()
        }
    }

    val pending = updates.filterNot { it.dismissed }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = NavBarClearance),
        ) {
            item {
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = ScreenMargin)
                        .padding(top = 28.dp),
                ) {
                    Masthead(
                        title = if (pending.isEmpty()) "Updates" else "${pending.size} waiting",
                        eyebrow = relativeAge(lastCheck)?.let { "Last checked $it" }
                            ?: "Not checked yet",
                        standfirst = if (pending.isEmpty()) {
                            "Watching ${tracked.size} module${if (tracked.size == 1) "" else "s"}."
                        } else {
                            null
                        },
                    )
                    Spacer(Modifier.height(24.dp))
                    ModexButton(
                        label = if (checking) "Checking" else "Check now",
                        icon = Icons.Rounded.Sync,
                        onClick = viewModel::checkForUpdates,
                        enabled = !checking,
                        loading = checking,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(32.dp))
                }
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    SectionHeading("Check automatically")
                    Spacer(Modifier.height(4.dp))
                    SegmentedControl(
                        options = UpdateFrequency.entries,
                        selected = settings.frequency,
                        onSelect = viewModel::setUpdateFrequency,
                        label = { it.label },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        settings.frequency.blurb +
                            if (settings.frequency.isAutomatic && settings.wifiOnly) ", on Wi-Fi" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(28.dp))
                }
            }

            item {
                RootNote(
                    rootAvailable = rootAvailable,
                    managerLabel = manager.label.takeIf { manager.available },
                    managerVersion = manager.version,
                    installedCount = installed.size,
                    onRetry = viewModel::refreshInstalled,
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                )
            }

            when {
                pending.isNotEmpty() -> {
                    item {
                        Column(Modifier.padding(horizontal = ScreenMargin)) {
                            Spacer(Modifier.height(32.dp))
                            SectionHeading(if (pending.size == 1) "1 update" else "${pending.size} updates")
                            Spacer(Modifier.height(4.dp))
                            Hairline()
                        }
                    }
                    items(pending, key = { it.uid }) { record ->
                        UpdateEntry(
                            record = record,
                            modifier = Modifier.padding(horizontal = ScreenMargin),
                            onOpen = { onOpenModule(record.uid) },
                            onDownload = {
                                viewModel.module(record.uid)?.let { viewModel.installModule(it) }
                            },
                            onDismiss = { viewModel.dismissUpdate(record.uid) },
                        )
                    }
                }

                tracked.isEmpty() -> item {
                    EmptyState(
                        icon = Icons.Rounded.CheckCircle,
                        title = "Nothing watched yet",
                        body = "Star a module in the catalogue and Modex will tell you when a new " +
                            "version lands. With root granted, it also checks everything already " +
                            "installed.",
                    )
                }

                else -> item {
                    EmptyState(
                        icon = Icons.Rounded.CheckCircle,
                        title = "Everything is current",
                        body = "Nothing you watch has a newer version right now.",
                    )
                }
            }

            if (installed.isNotEmpty()) {
                item {
                    Column(Modifier.padding(horizontal = ScreenMargin)) {
                        Spacer(Modifier.height(32.dp))
                        SectionHeading("Installed on this device")
                        Spacer(Modifier.height(4.dp))
                        Hairline()
                    }
                }
                items(installed, key = { it.moduleId }) { module ->
                    InstalledRow(module, Modifier.padding(horizontal = ScreenMargin))
                }
            }
        }
        StatusBarScrim()
    }
}

/**
 * Explains what the checker can actually see.
 *
 * Without root the comparison is against the version the module was at when it
 * was starred, which is a genuinely weaker answer — saying so is better than
 * quietly reporting "up to date" from a baseline the user never chose.
 *
 * A tinted card before, a ruled paragraph now. It is a caveat, and a caveat that
 * fills a coloured box reads as an error even when root is working fine.
 */
@Composable
private fun RootNote(
    rootAvailable: Boolean?,
    managerLabel: String?,
    managerVersion: String,
    installedCount: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val granted = rootAvailable == true

    Column(modifier.fillMaxWidth()) {
        Hairline()
        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Eyebrow(
                    when {
                        managerLabel != null ->
                            "$managerLabel $managerVersion".trim() + " · $installedCount modules"

                        granted -> "Root granted · $installedCount modules"
                        else -> "Root not granted"
                    },
                    color = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        granted && managerLabel != null ->
                            "Updates compare against what is installed, and modules can be " +
                                "installed from inside Modex."

                        granted -> "Updates compare against what is installed."
                        else ->
                            "Comparing against the version each module was at when you starred " +
                                "it. Grant root to compare against what you actually have, and " +
                                "to install from here."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!granted) {
                Spacer(Modifier.width(12.dp))
                TextAction("Grant", onClick = onRetry)
            }
        }
        Hairline()
    }
}

/** One installed module, straight from /data/adb/modules. */
@Composable
private fun InstalledRow(module: InstalledModule, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    module.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    listOfNotNull(
                        module.version.takeIf { it.isNotBlank() },
                        module.author.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (!module.enabled) {
                Eyebrow("Disabled")
            }
        }
        Hairline(strength = 0.7f)
    }
}

/**
 * One pending update.
 *
 * The version delta is the headline — it is the only thing on the row anyone
 * reads — so it sits directly under the name at monospace, with the target
 * version in the accent. The actions are text, not buttons: there can be twenty
 * of these on screen and twenty filled buttons is a wall.
 */
@Composable
private fun UpdateEntry(
    record: UpdateRecord,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(vertical = 18.dp),
        ) {
            Text(
                record.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    record.installedVersion,
                    style = VersionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "→",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    record.availableVersion,
                    style = VersionStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    record.sourceName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (!record.changelog.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    record.changelog,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextAction("Install", onClick = onDownload)
                TextAction(
                    "Skip",
                    onClick = onDismiss,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Hairline(strength = 0.7f)
    }
}

