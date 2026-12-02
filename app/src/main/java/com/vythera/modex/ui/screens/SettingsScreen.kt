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
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vythera.modex.BuildConfig
import com.vythera.modex.data.model.Skin
import com.vythera.modex.data.model.ThemeMode
import com.vythera.modex.data.model.UpdateFrequency
import com.vythera.modex.ui.NavBarClearance
import com.vythera.modex.ui.components.Eyebrow
import com.vythera.modex.ui.components.FooterNote
import com.vythera.modex.ui.components.Hairline
import com.vythera.modex.ui.components.Masthead
import com.vythera.modex.ui.components.ModexButton
import com.vythera.modex.ui.components.ModexOutlineAction
import com.vythera.modex.ui.components.ScreenMargin
import com.vythera.modex.ui.components.SectionHeading
import com.vythera.modex.ui.components.SegmentedControl
import com.vythera.modex.ui.components.StatusBarScrim
import com.vythera.modex.ui.components.asFileSize
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.dynamicColorSupported
import com.vythera.modex.ui.theme.glassSupported

private const val BUY_ME_A_COFFEE = "https://narzo7.gumroad.com/l/nhlevz"

@Composable
fun SettingsScreen(
    viewModel: ModexViewModel,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
    }

    var token by remember(settings.githubToken) { mutableStateOf(settings.githubToken) }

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
                        .padding(top = 28.dp, bottom = 12.dp),
                ) {
                    Masthead(title = "Settings")
                }
            }

            item {
                Section("Theme") {
                    SegmentedControl(
                        options = Skin.entries,
                        selected = settings.skin,
                        onSelect = viewModel::setSkin,
                        label = { it.label },
                    )
                    Text(
                        settings.skin.blurb,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Section("Appearance") {
                    SegmentedControl(
                        options = ThemeMode.entries,
                        selected = settings.theme,
                        onSelect = viewModel::setTheme,
                        label = { it.label },
                    )
                    if (!settings.skin.isGlass) {
                        SwitchRow(
                            title = "Material You",
                            subtitle = if (dynamicColorSupported) {
                                "Take the palette from your wallpaper"
                            } else {
                                "Needs Android 12 or newer"
                            },
                            checked = settings.dynamicColor,
                            enabled = dynamicColorSupported,
                            onChange = viewModel::setDynamicColor,
                        )
                    }
                    SwitchRow(
                        title = "Reduce motion",
                        subtitle = if (settings.skin.isGlass) {
                            "Stops the background drifting and shortens transitions"
                        } else {
                            "Swap the expressive springs for plain easing"
                        },
                        checked = settings.reduceMotion,
                        onChange = viewModel::setReduceMotion,
                    )
                }
            }

            // The glass controls tune an effect the Expressive skin does not
            // have, so they are absent rather than disabled under it.
            if (settings.skin.isGlass) {
                item {
                    Section("Glass") {
                        Text(
                            if (glassSupported) {
                                "The navigation bar, the search field and a module's action bar are " +
                                    "panes of glass: they sample what is behind them, blur it and bend " +
                                    "it at the edges. Everything else is deliberately flat."
                            } else {
                                "Real glass needs Android 12 or newer. On this device the panes render " +
                                    "as plain tinted fills, and the controls below do nothing."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SwitchRow(
                            title = "Plain panes",
                            subtitle = "Turn the effect off and save the blur; the layout is unchanged",
                            checked = settings.reduceGlass,
                            enabled = glassSupported,
                            onChange = viewModel::setReduceGlass,
                        )

                        val tunable = glassSupported && !settings.reduceGlass
                        SliderRow(
                            title = "Blur",
                            value = settings.glassBlur,
                            range = 0f..48f,
                            enabled = tunable,
                            onChange = viewModel::setGlassBlur,
                            format = { "${it.toInt()}dp" },
                        )
                        SliderRow(
                            title = "Refraction",
                            value = settings.glassRefraction,
                            range = 0f..2f,
                            enabled = tunable,
                            onChange = viewModel::setGlassRefraction,
                            format = { String.format("%.1f×", it) },
                        )
                        SliderRow(
                            title = "Edge",
                            value = settings.glassEdge,
                            range = 0f..2f,
                            enabled = tunable,
                            onChange = viewModel::setGlassEdge,
                            format = { String.format("%.1f×", it) },
                        )
                    }
                }
            }

            item {
                Section("Update checks") {
                    SegmentedControl(
                        options = UpdateFrequency.entries,
                        selected = settings.frequency,
                        onSelect = viewModel::setUpdateFrequency,
                        label = { it.label },
                    )
                    SwitchRow(
                        title = "Wi-Fi only",
                        subtitle = "Skip checks on mobile data",
                        checked = settings.wifiOnly,
                        enabled = settings.frequency.isAutomatic,
                        onChange = viewModel::setWifiOnly,
                    )
                    SwitchRow(
                        title = "Only while charging",
                        subtitle = "Kinder to battery, less timely",
                        checked = settings.requiresCharging,
                        enabled = settings.frequency.isAutomatic,
                        onChange = viewModel::setRequiresCharging,
                    )
                    SwitchRow(
                        title = "Notify me",
                        subtitle = "Post a notification when updates are found",
                        checked = settings.notify,
                        onChange = viewModel::setNotify,
                    )
                }
            }

            item {
                Section("GitHub access") {
                    Text(
                        "Unauthenticated GitHub search allows 10 requests a minute, which caps how " +
                            "much of the uncurated long tail Modex can index. A personal access " +
                            "token with no scopes raises that ceiling. It is stored on device and " +
                            "sent only to api.github.com.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Personal access token (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ModexOutlineAction(
                        label = "Save token",
                        onClick = { viewModel.setGithubToken(token) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                Section("Storage") {
                    Text(
                        "Cached catalogue and HTTP responses: " +
                            (viewModel.cacheBytes().asFileSize() ?: "empty"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ModexOutlineAction(
                        label = "Clear cache and re-scrape",
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = viewModel::clearCache,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(36.dp))
                    SectionHeading("More")
                    Spacer(Modifier.height(4.dp))
                    Hairline()
                    NavigationRow(
                        title = "Sources",
                        subtitle = "Choose which repositories Modex scrapes, and add your own",
                        onClick = onOpenSources,
                    )
                    NavigationRow(
                        title = "About Modex",
                        subtitle = "How it works, what root is used for, and privacy",
                        onClick = onOpenAbout,
                    )
                }
            }

            item {
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    Spacer(Modifier.height(40.dp))
                    Eyebrow("Support Modex", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Modex is free, has no ads and tracks nothing. If it saved you trawling " +
                            "four repos by hand, a coffee genuinely helps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    ModexButton(
                        label = "Buy me a coffee",
                        icon = Icons.Rounded.Coffee,
                        onClick = { open(BUY_ME_A_COFFEE) },
                        modifier = Modifier.fillMaxWidth(),
                        container = MaterialTheme.colorScheme.tertiary,
                        content = MaterialTheme.colorScheme.onTertiary,
                    )
                }
            }

            item {
                Spacer(Modifier.height(40.dp))
                FooterNote("Modex ${BuildConfig.VERSION_NAME}")
            }
        }
        StatusBarScrim()
    }
}

/** A settings group: eyebrow, rule, then its rows. */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        SectionHeading(title)
        Hairline()
        content()
    }
}

/** Row that pushes a sub-screen. The whole row is the target. */
@Composable
private fun NavigationRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(3.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Hairline(strength = 0.7f)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/**
 * A glass parameter.
 *
 * The value is shown because these are the one place in the app where a number
 * is the point — "24dp" tells you where you are in the range in a way a bare
 * track does not, and the effect is subtle enough that you often cannot tell by
 * looking.
 *
 * The thumb is driven from local state and only written to DataStore when the
 * drag ends. Persisting on every pixel meant each frame of a drag did a disk
 * write, re-emitted the settings flow, recomposed the screen and re-rendered
 * every glass pane at a new blur radius — which is exactly as slow as it
 * sounds, and made the sliders feel stuck to the finger.
 */
@Composable
private fun SliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    format: (Float) -> String,
) {
    var live by remember(value) { mutableFloatStateOf(value) }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(
                title,
                modifier = Modifier.weight(1f),
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
            )
            Text(
                format(live),
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
            )
        }
        Slider(
            value = live,
            onValueChange = { live = it },
            onValueChangeFinished = { onChange(live) },
            valueRange = range,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
