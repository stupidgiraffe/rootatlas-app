@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.vythera.modex.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.vythera.modex.ui.components.EdgeScrim
import com.vythera.modex.ui.components.InstallSheet
import com.vythera.modex.ui.nav.Destination
import com.vythera.modex.ui.nav.Routes
import com.vythera.modex.ui.screens.AboutScreen
import com.vythera.modex.ui.screens.BrowseScreen
import com.vythera.modex.ui.screens.HomeScreen
import com.vythera.modex.ui.screens.ModuleDetailScreen
import com.vythera.modex.ui.screens.SettingsScreen
import com.vythera.modex.ui.screens.SourcesScreen
import com.vythera.modex.ui.screens.UpdatesScreen
import com.vythera.modex.ui.state.ModexViewModel
import com.vythera.modex.ui.theme.AmbientBackground
import com.vythera.modex.ui.theme.GlassShape
import com.vythera.modex.ui.theme.LocalGlassBackdrop
import com.vythera.modex.ui.theme.LocalGlassBlur
import com.vythera.modex.ui.theme.LocalGlassEdge
import com.vythera.modex.ui.theme.LocalGlassRefraction
import com.vythera.modex.ui.theme.PillShape
import com.vythera.modex.ui.theme.glass
import com.vythera.modex.ui.theme.glassSkin
import com.vythera.modex.ui.theme.glassSupported

/**
 * How much room the floating navigation bar needs at the foot of a screen.
 *
 * Screens pad their own scrolling content by this rather than being inset by a
 * Scaffold, because the whole point of a floating glass bar is that the list
 * runs *underneath* it. Inset content would leave the pane blurring a strip of
 * empty background, which looks like a bug rather than an effect.
 */
val NavBarClearance = 108.dp

@Composable
fun ModexAppUi(
    viewModel: ModexViewModel,
    deepLink: String?,
    onDeepLinkHandled: () -> Unit,
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val snackbarHost = remember { SnackbarHostState() }
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val updates by viewModel.updates.collectAsStateWithLifecycle()
    val installState by viewModel.install.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val pendingUpdates = updates.count { !it.dismissed }

    // Set when Browse is opened from Home's search box, so the keyboard comes
    // up on arrival rather than needing a second tap on the field.
    var focusSearch by remember { mutableStateOf(false) }

    LaunchedEffect(toast?.id) {
        toast?.let {
            snackbarHost.showSnackbar(it.text)
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(deepLink) {
        val link = deepLink ?: return@LaunchedEffect
        val uid = link.substringAfter("rootatlas://module/", "").ifBlank { null }
        when {
            uid == null -> Unit
            uid == "updates" -> navController.navigate(Destination.UPDATES.route)
            else -> navController.navigate(Routes.detail(android.net.Uri.decode(uid)))
        }
        onDeepLinkHandled()
    }

    // The bar belongs to tabs only. Detail, Sources and About are pushed
    // screens; keeping it would imply they are destinations of equal standing.
    val showBar = Destination.fromRoute(currentRoute) != null

    // Two layers, and the split is not optional.
    //
    // A pane may only sample a layer it is not itself drawn inside. Give every
    // pane one layer covering the whole tree and the panes inside that tree
    // re-enter it on each draw: RenderNode recurses until libhwui overflows its
    // stack and the process dies natively, with no Kotlin frame to point at.
    //
    // So the navigation bar, which is drawn outside the content, samples
    // [contentBackdrop] and genuinely blurs the catalogue scrolling past. Panes
    // that live inside a screen — the search field, a module's action bar —
    // sample [ambientBackdrop], which captures the ground only. They blur the
    // wash rather than the rows, which is the same trade the Vyxel shell makes.
    val ambientBackdrop = rememberLayerBackdrop { drawContent() }
    val contentBackdrop = rememberLayerBackdrop { drawContent() }

    // Three conditions, all of which must hold: the skin has to be Glass, the
    // device has to be API 31+ for RenderEffect, and the user must not have
    // switched the panes off.
    val glass = settings.skin.isGlass
    val glassOn = glass && glassSupported && !settings.reduceGlass

    if (installState.module != null) {
        InstallSheet(
            state = installState,
            onDismiss = viewModel::dismissInstall,
            onReboot = viewModel::rebootDevice,
        )
    }

    CompositionLocalProvider(
        LocalGlassBlur provides settings.glassBlur,
        LocalGlassRefraction provides settings.glassRefraction,
        LocalGlassEdge provides settings.glassEdge,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (glassOn) Modifier.layerBackdrop(contentBackdrop) else Modifier),
            ) {
                // The wallpaper belongs to the Glass skin. Expressive takes its
                // ground from the colour scheme, which under Material You is the
                // user's wallpaper already — painting a second one behind it
                // would fight the palette it generated.
                if (glass) {
                    AmbientBackground(
                        if (glassOn) Modifier.layerBackdrop(ambientBackdrop) else Modifier,
                    )
                }

                CompositionLocalProvider(
                    LocalGlassBackdrop provides ambientBackdrop.takeIf { glassOn },
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Destination.HOME.route,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(Destination.HOME.route) {
                            HomeScreen(
                                viewModel = viewModel,
                                onOpenModule = { navController.navigate(Routes.detail(it)) },
                                onOpenSearch = {
                                    focusSearch = true
                                    navController.navigate(Destination.BROWSE.route) {
                                        popUpTo(Destination.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenUpdates = { navController.navigate(Destination.UPDATES.route) },
                                onBrowseKind = { kind ->
                                    viewModel.clearFilters()
                                    viewModel.toggleKind(kind)
                                    focusSearch = false
                                    navController.navigate(Destination.BROWSE.route) {
                                        popUpTo(Destination.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                        composable(Destination.BROWSE.route) {
                            BrowseScreen(
                                viewModel = viewModel,
                                onOpenModule = { navController.navigate(Routes.detail(it)) },
                                autoFocus = focusSearch,
                            )
                        }
                        composable(Destination.UPDATES.route) {
                            UpdatesScreen(
                                viewModel = viewModel,
                                onOpenModule = { navController.navigate(Routes.detail(it)) },
                            )
                        }
                        composable(Destination.SETTINGS.route) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onOpenSources = { navController.navigate(Routes.SOURCES) },
                                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                            )
                        }
                        composable(Routes.SOURCES) {
                            SourcesScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }
                        composable(Routes.ABOUT) {
                            AboutScreen(onBack = { navController.popBackStack() })
                        }
                        composable(
                            route = Routes.DETAIL,
                            arguments = listOf(navArgument("uid") { type = NavType.StringType }),
                        ) { entry ->
                            val uid = entry.arguments?.getString("uid").orEmpty()
                            ModuleDetailScreen(
                                viewModel = viewModel,
                                uid = android.net.Uri.decode(uid),
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }

            // Under the bar, not inside it: rows scrolling past a detached pane
            // surface in the strip around and below it, and the fade is where
            // they go. Drawn before the bar so the pane sits on top of it.
            // Expressive's bar is opaque and edge-to-edge, so nothing can show
            // around it and the scrim would only mute the last row for nothing.
            if (showBar && glass) {
                EdgeScrim(
                    height = NavBarClearance,
                    fromTop = false,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // Outside the captured content layer, which is what lets this one
            // sample it. The alignment is resolved out here because `align` is
            // BoxScope's, and CompositionLocalProvider's content lambda is not.
            val bottomSlot = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()

            CompositionLocalProvider(
                LocalGlassBackdrop provides contentBackdrop.takeIf { glassOn },
            ) {
                Column(
                    modifier = bottomSlot,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SnackbarHost(snackbarHost)
                    if (showBar) {
                        ModexNavigationBar(
                            current = Destination.fromRoute(currentRoute),
                            updateCount = pendingUpdates,
                            onSelect = { destination ->
                                if (destination != Destination.BROWSE) focusSearch = false
                                navController.navigate(destination.route) {
                                    popUpTo(Destination.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * A floating pane, not a bar across the bottom.
 *
 * The edge-to-edge NavigationBar it replaces was a solid strip that cut the
 * screen off; detached and inset, the same four destinations read as a control
 * resting on the page. This is the app's primary piece of glass and the reason
 * the backdrop is captured at all — the catalogue visibly bends through it as
 * it scrolls past.
 *
 * Selection is a filled pill behind the icon plus the label appearing, rather
 * than the icon growing. Motion here is a fade and a shape, nothing that
 * bounces.
 */
@Composable
private fun ModexNavigationBar(
    current: Destination?,
    updateCount: Int,
    onSelect: (Destination) -> Unit,
) {
    if (!glassSkin) {
        ExpressiveNavigationBar(current, updateCount, onSelect)
        return
    }

    Row(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .fillMaxWidth()
            .height(64.dp)
            .glass(GlassShape, strong = true, vibrant = true)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        Destination.entries.forEach { destination ->
            val selected = destination == current
            val emphasis by animateFloatAsState(
                targetValue = if (selected) 1f else 0f,
                label = "navSelection",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(GlassShape)
                    .clickable { onSelect(destination) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(width = 46.dp, height = 28.dp)
                            .clip(PillShape)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f * emphasis),
                            ),
                    )
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.label,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    // The update count rides the icon rather than sitting in a
                    // badge slot, so an empty Updates tab has no furniture.
                    if (destination == Destination.UPDATES && updateCount > 0) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 1.dp)
                                .size(7.dp)
                                .clip(PillShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }

                Spacer(Modifier.height(3.dp))
                Text(
                    destination.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // Unselected labels sit over a translucent pane, so they lose
                    // contrast to whatever is behind it as well as to the dim.
                    // Stacking a 0.55 alpha on top of onSurfaceVariant made them
                    // genuinely hard to read on a light row.
                    modifier = Modifier.graphicsLayer { alpha = 0.85f + 0.15f * emphasis },
                )
            }
        }
    }
}

/**
 * Material's own navigation bar, restored for the Expressive skin.
 *
 * Edge to edge and opaque, with the selected icon popping on the expressive
 * spring and the update count in a real Badge. Nothing floats, so nothing needs
 * a backdrop — which is the whole difference between the two bars.
 */
@Composable
private fun ExpressiveNavigationBar(
    current: Destination?,
    updateCount: Int,
    onSelect: (Destination) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        Destination.entries.forEach { destination ->
            val selected = destination == current
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.12f else 1f,
                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                label = "navIconScale",
            )

            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(destination) },
                icon = {
                    val icon = @Composable {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label,
                            modifier = Modifier.graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            },
                        )
                    }
                    if (destination == Destination.UPDATES && updateCount > 0) {
                        BadgedBox(badge = { Badge { Text(updateCount.toString()) } }) { icon() }
                    } else {
                        icon()
                    }
                },
                label = {
                    Text(
                        destination.label,
                        fontWeight = if (selected) FontWeight.W800 else FontWeight.W600,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            )
        }
    }
}
