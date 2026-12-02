@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vythera.modex.data.model.Module
import com.vythera.modex.domain.ModuleGroup
import com.vythera.modex.ui.theme.ExpressiveCardShape
import com.vythera.modex.ui.theme.PillShape
import com.vythera.modex.ui.theme.VersionStyle
import com.vythera.modex.ui.theme.glassSkin

/**
 * One entry in the catalogue, in either skin.
 *
 * Expressive gives each module its own card — a container, an elevation and a
 * 26dp corner — so ten rows read as ten objects the eye enters one at a time.
 * Glass rules them off instead, so the same ten read as a single list, which is
 * what they are.
 *
 * The content is unchanged: art, name, blurb, family, version, stars and how
 * long ago the repo last saw the module change. That last one stays because for
 * this ecosystem it is the most useful signal on the row — an abandoned module
 * and a maintained one are otherwise indistinguishable.
 */
@Composable
fun ModuleRow(
    group: ModuleGroup,
    tracked: Boolean,
    onOpen: () -> Unit,
    onToggleTrack: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val module: Module = group.primary
    val glass = glassSkin

    // Expressive wraps the identical content in a card; Glass rules it off from
    // the row below. Only the container differs, which is why the body is shared
    // rather than written twice.
    val container: @Composable (@Composable () -> Unit) -> Unit = if (glass) {
        { body ->
            Column(modifier.fillMaxWidth()) {
                body()
                Hairline(strength = 0.7f)
            }
        }
    } else {
        { body ->
            Card(
                onClick = onOpen,
                modifier = modifier.fillMaxWidth(),
                shape = ExpressiveCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) { body() }
        }
    }

    container {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (glass) Modifier.clickable(onClick = onOpen) else Modifier)
                .padding(horizontal = if (glass) 0.dp else 14.dp, vertical = if (glass) 16.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(if (glass) 16.dp else 14.dp),
        ) {
            ModuleArt(moduleId = module.moduleId, kind = module.kind, size = 44.dp)

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        module.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (module.verified) VerifiedMark()
                }

                if (module.description.isNotBlank()) {
                    Text(
                        module.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (module.hasDerivedName) {
                    // The title above was recovered from this id, so with no
                    // blurb to show, showing the id is both the most useful
                    // thing available and the only way to tell two similarly
                    // named packages apart.
                    Text(
                        module.moduleId,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // One meta line, dot-separated, in reading order of usefulness.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KindLabel(module.kind, compact = true)

                    if (module.version.isNotBlank()) {
                        MetaDot()
                        Text(
                            module.version,
                            style = VersionStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    if (module.stars > 0) {
                        MetaDot()
                        Text(
                            "★ ${module.stars.compact()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }

                    relativeAge(module.updatedAt)?.let {
                        MetaDot()
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                // Only shown when the module is genuinely carried by more than
                // one repo, which is the case the collapsed row would otherwise
                // hide entirely.
                if (group.sourceCount > 1) {
                    Text(
                        // The version is appended only when the best copy
                        // actually declares one — plenty of repos index a module
                        // with no version at all, and the line was rendering as
                        // a trailing "newest" with nothing after it.
                        buildString {
                            append("In ${group.sourceCount} repos")
                            if (group.best.version.isNotBlank()) {
                                append(" · newest ${group.best.version}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            // Both actions stay on the row — dropping install from the list
            // would push every download through the detail screen — but they sit
            // side by side at low contrast rather than stacked as two filled
            // icon buttons, which is what made the old right-hand edge busy.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                RowAction(
                    icon = if (tracked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    description = if (tracked) "Stop watching" else "Watch for updates",
                    onClick = onToggleTrack,
                    tint = if (tracked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    },
                )
                RowAction(
                    icon = Icons.Rounded.Download,
                    description = "Install or download",
                    onClick = onDownload,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun RowAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color,
) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = Modifier
            .size(40.dp)
            .clip(PillShape)
            .clickable(onClick = onClick)
            .padding(10.dp),
    )
}

/**
 * The separator between meta fields.
 *
 * Glass only. Under Expressive the family is a filled badge and the meta row is
 * spaced rather than punctuated — a dot after a pill reads as a typo.
 */
@Composable
private fun MetaDot() {
    if (!glassSkin) return
    Text(
        "·",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
    )
}

/** A compact variant for shelves and update lists, without the actions column. */
@Composable
fun CompactModuleRow(
    name: String,
    meta: String,
    moduleId: String,
    kind: com.vythera.modex.data.model.ModuleKind,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ModuleArt(moduleId = moduleId, kind = kind, size = 36.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            trailing?.invoke()
        }
        Hairline(strength = 0.7f)
    }
}
