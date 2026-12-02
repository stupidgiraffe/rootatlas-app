@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.vythera.modex.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.data.model.Module
import com.vythera.modex.ui.components.EdgeScrim
import com.vythera.modex.ui.components.EmptyState
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.InfoRow
import com.vythera.modex.ui.components.KindLabel
import com.vythera.modex.ui.components.ModexButton
import com.vythera.modex.ui.components.ModuleArt
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.components.TextAction
import com.vythera.modex.ui.components.VerifiedMark
import com.vythera.modex.ui.components.accent
import com.vythera.modex.ui.components.asFileSize
import com.vythera.modex.ui.components.compact
import com.vythera.modex.ui.components.relativeAge
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.GlassShape
import com.vythera.modex.ui.theme.PillShape
import com.vythera.modex.ui.theme.VersionStyle
import com.vythera.modex.ui.theme.glass
import com.vythera.modex.ui.theme.glassSkin

/**
 * One module, read as an article.
 *
 * The two buttons that used to sit under the header now ride a glass bar pinned
 * to the foot of the screen. On a page this long the primary action was
 * scrolling away within a swipe, and the detail screen exists to end in an
 * install — the action should be reachable from wherever you stopped reading.
 */
@Composable
fun ModuleDetailScreen(
    viewModel: ModexViewModel,
    uid: String,
    onBack: () -> Unit,
) {
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val tracked by viewModel.trackedUids.collectAsStateWithLifecycle()
    val rootAvailable by viewModel.rootAvailable.collectAsStateWithLifecycle()
    val module = catalog.modules.firstOrNull { it.uid == uid }

    if (module == null) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            BackButton(onBack, Modifier.padding(start = ScreenMargin - 10.dp, top = 8.dp))
            EmptyState(
                icon = Icons.Rounded.BugReport,
                title = "Module not in the catalogue",
                body = "It may have come from a source that is now switched off, or been " +
                    "removed upstream since the last sync.",
            )
        }
        return
    }

    val context = LocalContext.current
    val installState by viewModel.install.collectAsStateWithLifecycle()
    val isTracked = module.uid in tracked
    val manager = installState.manager

    // Deliberately no root probe here. Opening a module to read about it should
    // never pop a su dialog; detection happens on the Updates screen, or on the
    // first tap of the action below. Until something has actually asked, assume
    // root is possible and let the tap resolve it — installModule falls back to
    // a plain download when no manager turns up.
    val rootRuledOut = rootAvailable == false && !manager.available
    val offerInstall = !rootRuledOut

    fun open(url: String?) {
        val target = url?.takeIf { it.isNotBlank() } ?: return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, target.toUri())) }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item { DetailHeader(module, onBack) }

            if (module.description.isNotBlank()) {
                item {
                    Text(
                        module.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = ScreenMargin),
                    )
                }
            }

            item {
                Text(
                    when {
                        manager.available ->
                            "Installs through ${manager.label} and asks before rebooting. You " +
                                "will see the installer's own output."

                        offerInstall ->
                            "Installs through your root manager, or downloads the file if there " +
                                "is no root."

                        !module.hasDownload ->
                            "Found by crawling GitHub, so its release has not been looked up " +
                                "yet — that happens on the first tap."

                        else -> "Saved to Downloads. Install it with your root manager."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = ScreenMargin)
                        .padding(top = 16.dp),
                )
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(36.dp))
                    SectionHeading("Details")
                    Spacer(Modifier.height(4.dp))
                    Hairline()
                    InfoRow("Module id", module.moduleId)
                    if (module.author.isNotBlank()) InfoRow("Author", module.author)
                    if (module.version.isNotBlank()) InfoRow("Version", module.version)
                    if (module.versionCode > 0) {
                        InfoRow("Version code", module.versionCode.toString())
                    }
                    InfoRow("Family", module.kind.label)
                    InfoRow("Source", module.sourceName.ifBlank { module.sourceId })
                    relativeAge(module.updatedAt)?.let { InfoRow("Last updated", it) }
                    module.sizeBytes.asFileSize()?.let { InfoRow("Size", it) }
                    if (module.stars > 0) InfoRow("Stars", module.stars.compact())
                    InfoRow(
                        "Update source",
                        // Worth surfacing: a module with an updateJson is checked
                        // against the author's own feed, which is strictly better
                        // than trusting whatever a repo last indexed.
                        if (!module.updateJson.isNullOrBlank()) {
                            "updateJson (author's own feed)"
                        } else {
                            "Repository index"
                        },
                    )

                    // Another table row rather than a wrapped band of tags under
                    // it. Set as eyebrows, the tags were visually identical to
                    // the labels in the left-hand column, so a lone category
                    // read as a table row whose value had failed to load.
                    if (module.categories.isNotEmpty()) {
                        InfoRow("Categories", module.categories.take(12).joinToString(" · "))
                    }
                }
            }

            if (module.versions.size > 1) {
                item {
                    Column(Modifier.padding(horizontal = ScreenMargin)) {
                        Spacer(Modifier.height(36.dp))
                        SectionHeading("Version history")
                        Spacer(Modifier.height(4.dp))
                        Hairline()
                        module.versions.take(12).forEach { version ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        version.version,
                                        style = VersionStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val meta = listOfNotNull(
                                        relativeAge(version.timestamp),
                                        version.sizeBytes.asFileSize(),
                                    ).joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!version.changelog.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            version.changelog,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (!version.zipUrl.isNullOrBlank()) {
                                    Icon(
                                        Icons.Rounded.Download,
                                        contentDescription = "Download ${version.version}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(PillShape)
                                            .clickable {
                                                viewModel.download(
                                                    module.copy(downloadUrl = version.zipUrl),
                                                )
                                            }
                                            .padding(10.dp),
                                    )
                                }
                            }
                            Hairline(strength = 0.7f)
                        }
                    }
                }
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(36.dp))
                    SectionHeading("Links")
                    Spacer(Modifier.height(4.dp))
                    Hairline()
                    module.homepage?.let {
                        LinkRow("Source repository", Icons.Rounded.Code) { open(it) }
                    }
                    module.support?.let {
                        LinkRow("Support and issues", Icons.Rounded.BugReport) { open(it) }
                    }
                    module.readmeUrl?.let {
                        LinkRow("Read the docs", Icons.Rounded.Code) { open(it) }
                    }
                    module.donate?.let {
                        LinkRow("Donate to the author", Icons.Rounded.Favorite) { open(it) }
                    }
                }
            }

            if (offerInstall && module.hasDownload) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ScreenMargin, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TextAction(
                            "Download the zip instead",
                            onClick = { viewModel.download(module) },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        StatusBarScrim()

        EdgeScrim(
            height = 120.dp,
            fromTop = false,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        ActionBar(
            primaryLabel = when {
                offerInstall -> "Install"
                module.hasDownload -> "Download"
                else -> "Find release"
            },
            primaryIcon = if (offerInstall) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
            onPrimary = {
                if (offerInstall) viewModel.installModule(module) else viewModel.download(module)
            },
            tracked = isTracked,
            onToggleTrack = { viewModel.toggleTracked(module) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * The one pane of glass on this screen.
 *
 * Holds the install action and the watch toggle, and nothing else — a bar that
 * accumulates a share button and an overflow menu stops being an action and
 * starts being a toolbar.
 */
@Composable
private fun ActionBar(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: () -> Unit,
    tracked: Boolean,
    onToggleTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .fillMaxWidth()
            .then(
                // Expressive has no backdrop to sample, so the bar becomes an
                // opaque container instead. It still floats — the position is
                // the useful part, not the material.
                if (glassSkin) {
                    Modifier.glass(GlassShape, strong = true)
                } else {
                    Modifier
                        .clip(GlassShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                },
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ModexButton(
            label = primaryLabel,
            icon = primaryIcon,
            onClick = onPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (tracked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = if (tracked) "Stop watching" else "Watch for updates",
            tint = if (tracked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .size(52.dp)
                .clip(PillShape)
                .clickable(onClick = onToggleTrack)
                .padding(15.dp),
        )
    }
}

/**
 * The masthead for a module.
 *
 * The family's colour washes out of the top of the screen rather than filling a
 * badge — the one place the kind accent is allowed to be large, because here
 * there is exactly one of them.
 */
@Composable
private fun DetailHeader(module: Module, onBack: () -> Unit) {
    val accent = module.kind.accent()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to accent.copy(alpha = 0.16f),
                    1f to Color.Transparent,
                ),
            )
            .statusBarsPadding()
            .padding(bottom = 28.dp),
    ) {
        BackButton(onBack, Modifier.padding(start = ScreenMargin - 10.dp, top = 6.dp))
        Spacer(Modifier.height(16.dp))

        Column(Modifier.padding(horizontal = ScreenMargin)) {
            ModuleArt(moduleId = module.moduleId, kind = module.kind, size = 64.dp)
            Spacer(Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KindLabel(module.kind)
                if (module.verified) VerifiedMark()
            }
            Spacer(Modifier.height(10.dp))

            Text(
                module.displayName,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (module.version.isNotBlank()) {
                    Text(
                        module.version,
                        style = VersionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (module.author.isNotBlank()) {
                    Text(
                        "by ${module.author}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Icon(
        Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back",
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .size(44.dp)
            .clip(PillShape)
            .clickable(onClick = onBack)
            .padding(11.dp),
    )
}

@Composable
private fun LinkRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(14.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Hairline(strength = 0.7f)
    }
}
