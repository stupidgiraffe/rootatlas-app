package com.vythera.modex.ui.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.ui.graphics.vector.ImageVector

/** Top-level places; source configuration remains under Settings. */
enum class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Explore),
    BROWSE("browse", "Browse", Icons.Rounded.Search),
    FAVORITES("favorites", "Favorites", Icons.Rounded.Bookmark),
    UPDATES("updates", "Updates", Icons.Rounded.SystemUpdateAlt),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings);

    companion object {
        fun fromRoute(route: String?): Destination? = entries.firstOrNull { it.route == route }
    }
}

object Routes {
    const val FAVORITE_DETAIL = "favorite/{key}"
    fun favoriteDetail(key: String): String = "favorite/" + android.net.Uri.encode(key)

    const val DETAIL = "module/{uid}"
    const val SOURCES = "sources"
    const val ABOUT = "about"

    /**
     * Module ids contain slashes for GitHub-sourced entries (`owner/repo`),
     * which would otherwise read as extra path segments and truncate the
     * argument. Encoding here and decoding on read is the whole fix.
     */
    fun detail(uid: String): String = "module/" + android.net.Uri.encode(uid)
}
