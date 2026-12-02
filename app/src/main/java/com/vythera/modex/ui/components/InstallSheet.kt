@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vythera.modex.install.InstallPhase
import com.vythera.modex.install.InstallState
import com.vythera.modex.ui.theme.PanelShape
import com.vythera.modex.ui.theme.SheetShape

/**
 * The install console.
 *
 * Shows the root manager's own stdout rather than a spinner and a verdict,
 * because that output is usually the only explanation of *why* a module refused
 * — a kernel check, a missing dependency, an architecture mismatch. Magisk shows
 * it for the same reason.
 *
 * Deliberately the one piece of floating chrome that is *not* glass. The sheet
 * arrives in its own window, so it cannot sample the backdrop layer the rest of
 * the chrome shares, and a console whose text competes with a blurred catalogue
 * behind it is a worse console. Solid, quiet, legible.
 */
@Composable
fun InstallSheet(
    state: InstallState,
    onDismiss: () -> Unit,
    onReboot: () -> Unit,
) {
    if (state.module == null) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    // Follow the tail, the way a terminal does.
    LaunchedEffect(state.log.size) {
        if (state.log.isNotEmpty()) listState.animateScrollToItem(state.log.lastIndex)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!state.running) onDismiss() },
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Eyebrow(
                        when (val phase = state.phase) {
                            is InstallPhase.Downloading ->
                                if (phase.total > 0) {
                                    "Downloading · ${(phase.fraction * 100).toInt()}%"
                                } else {
                                    "Downloading"
                                }

                            InstallPhase.Installing -> "Installing with ${state.manager.label}"
                            is InstallPhase.Done -> if (phase.success) "Installed" else "Failed"
                            InstallPhase.Idle -> ""
                        },
                        color = when (val phase = state.phase) {
                            is InstallPhase.Done -> if (phase.success) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }

                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        state.module.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                    )
                }
                when (val phase = state.phase) {
                    is InstallPhase.Done -> Icon(
                        if (phase.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = if (phase.success) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )

                    else -> QuietLoader()
                }
            }

            val phase = state.phase
            if (phase is InstallPhase.Downloading && phase.total > 0) {
                ThinProgress(phase.fraction)
            }

            // Fixed height so the sheet does not jump on every appended line.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 320.dp)
                    .clip(PanelShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(state.log) { line ->
                    Text(
                        line,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = if (line.startsWith("$ ")) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            if (state.finished) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.succeeded) {
                        ModexButton(
                            label = "Reboot now",
                            icon = Icons.Rounded.RestartAlt,
                            onClick = onReboot,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    ModexOutlineAction(
                        label = if (state.succeeded) "Later" else "Close",
                        onClick = onDismiss,
                        modifier = if (state.succeeded) Modifier else Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
