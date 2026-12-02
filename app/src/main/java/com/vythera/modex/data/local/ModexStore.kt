package com.vythera.modex.data.local

import com.vythera.modex.domain.FavoriteSnapshot
import com.vythera.modex.domain.FavoritesJson
import com.vythera.modex.domain.toggleFavorite
import com.vythera.modex.domain.mergeFavorites
import com.vythera.modex.data.model.Module
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.data.model.CrawlCursor
import com.vythera.modex.data.model.Skin
import com.vythera.modex.data.model.SortOrder
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.ThemeMode
import com.vythera.modex.data.model.UpdateFrequency
import com.vythera.modex.data.model.UpdateRecord
import com.vythera.modex.data.source.BuiltInSources
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("modex")

/**
 * Everything Modex remembers between launches, except the module catalog
 * itself (which is too big for DataStore and lives in [CatalogCache]).
 *
 * Reads are Flows so the UI recomposes when a background worker changes
 * something — the Updates badge lighting up mid-scroll is this, not polling.
 */
class ModexStore(private val context: Context) {

    private object Keys {
        val skin = stringPreferencesKey("skin")
        val theme = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val reduceGlass = booleanPreferencesKey("reduce_glass")
        val glassBlur = floatPreferencesKey("glass_blur")
        val glassRefraction = floatPreferencesKey("glass_refraction")
        val glassEdge = floatPreferencesKey("glass_edge")
        val reduceMotion = booleanPreferencesKey("reduce_motion")

        val frequency = stringPreferencesKey("update_frequency")
        val wifiOnly = booleanPreferencesKey("update_wifi_only")
        val requiresCharging = booleanPreferencesKey("update_charging")
        val notify = booleanPreferencesKey("update_notify")

        val enabledSources = stringSetPreferencesKey("enabled_sources")
        val customSources = stringPreferencesKey("custom_sources")
        val githubToken = stringPreferencesKey("github_token")

        val favorites = stringPreferencesKey("favorite_snapshots_v1")
        val tracked = stringSetPreferencesKey("tracked_modules")
        val baselines = stringPreferencesKey("tracked_baselines")
        val cursors = stringPreferencesKey("crawl_cursors")
        val recentSearches = stringPreferencesKey("recent_searches")
        val updates = stringPreferencesKey("update_records")

        val lastSyncAt = longPreferencesKey("last_sync_at")
        val lastCheckAt = longPreferencesKey("last_check_at")
        val sortOrder = stringPreferencesKey("sort_order")
        val onboarded = booleanPreferencesKey("onboarded")
    }

    // ---- appearance -------------------------------------------------------

    val skin: Flow<Skin> = read { prefs ->
        prefs[Keys.skin]?.let { runCatching { Skin.valueOf(it) }.getOrNull() } ?: Skin.GLASS
    }

    /** Expressive only; the glass skin fixes its palette. */
    val dynamicColor: Flow<Boolean> = read { it[Keys.dynamicColor] ?: true }

    val themeMode: Flow<ThemeMode> = read { prefs ->
        prefs[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
    }
    /** On turns the panes into plain tinted fills; the layout is unchanged. */
    val reduceGlass: Flow<Boolean> = read { it[Keys.reduceGlass] ?: false }
    val glassBlur: Flow<Float> = read { it[Keys.glassBlur] ?: 24f }
    val glassRefraction: Flow<Float> = read { it[Keys.glassRefraction] ?: 1f }
    val glassEdge: Flow<Float> = read { it[Keys.glassEdge] ?: 1f }
    val reduceMotion: Flow<Boolean> = read { it[Keys.reduceMotion] ?: false }

    suspend fun setSkin(value: Skin) = write { it[Keys.skin] = value.name }
    suspend fun setDynamicColor(on: Boolean) = write { it[Keys.dynamicColor] = on }
    suspend fun setThemeMode(mode: ThemeMode) = write { it[Keys.theme] = mode.name }
    suspend fun setReduceGlass(on: Boolean) = write { it[Keys.reduceGlass] = on }
    suspend fun setGlassBlur(value: Float) = write { it[Keys.glassBlur] = value }
    suspend fun setGlassRefraction(value: Float) = write { it[Keys.glassRefraction] = value }
    suspend fun setGlassEdge(value: Float) = write { it[Keys.glassEdge] = value }
    suspend fun setReduceMotion(on: Boolean) = write { it[Keys.reduceMotion] = on }

    // ---- update checking --------------------------------------------------

    val updateFrequency: Flow<UpdateFrequency> = read { prefs ->
        prefs[Keys.frequency]?.let { runCatching { UpdateFrequency.valueOf(it) }.getOrNull() }
            ?: UpdateFrequency.DAILY
    }
    val wifiOnly: Flow<Boolean> = read { it[Keys.wifiOnly] ?: true }
    val requiresCharging: Flow<Boolean> = read { it[Keys.requiresCharging] ?: false }
    val notifyOnUpdate: Flow<Boolean> = read { it[Keys.notify] ?: true }

    suspend fun setUpdateFrequency(value: UpdateFrequency) = write { it[Keys.frequency] = value.name }
    suspend fun setWifiOnly(on: Boolean) = write { it[Keys.wifiOnly] = on }
    suspend fun setRequiresCharging(on: Boolean) = write { it[Keys.requiresCharging] = on }
    suspend fun setNotifyOnUpdate(on: Boolean) = write { it[Keys.notify] = on }

    // ---- sources ----------------------------------------------------------

    val enabledSourceIds: Flow<Set<String>> = read {
        it[Keys.enabledSources] ?: BuiltInSources.defaultEnabled
    }

    val customSources: Flow<List<SourceDescriptor>> = read { prefs ->
        decodeList(prefs[Keys.customSources], SourceDescriptor.serializer())
    }

    val githubToken: Flow<String> = read { it[Keys.githubToken].orEmpty() }

    suspend fun setSourceEnabled(id: String, enabled: Boolean) = write { prefs ->
        val current = prefs[Keys.enabledSources] ?: BuiltInSources.defaultEnabled
        prefs[Keys.enabledSources] = if (enabled) current + id else current - id
    }

    suspend fun addCustomSource(descriptor: SourceDescriptor) = write { prefs ->
        val current = decodeList(prefs[Keys.customSources], SourceDescriptor.serializer())
        if (current.none { it.id == descriptor.id }) {
            prefs[Keys.customSources] = encodeList(current + descriptor, SourceDescriptor.serializer())
            prefs[Keys.enabledSources] =
                (prefs[Keys.enabledSources] ?: BuiltInSources.defaultEnabled) + descriptor.id
        }
    }

    suspend fun removeCustomSource(id: String) = write { prefs ->
        val current = decodeList(prefs[Keys.customSources], SourceDescriptor.serializer())
        prefs[Keys.customSources] =
            encodeList(current.filterNot { it.id == id }, SourceDescriptor.serializer())
        prefs[Keys.enabledSources] =
            (prefs[Keys.enabledSources] ?: BuiltInSources.defaultEnabled) - id
    }

    suspend fun setGithubToken(token: String) = write {
        // Remove embedded clipboard line breaks before persisting auth headers.
        it[Keys.githubToken] = token.filterNot(Char::isWhitespace)
    }

    /**
     * Where each resumable source's crawl stopped.
     *
     * The GitHub sources cannot finish inside one sync, so without this the
     * catalog would re-fetch page 1 every time and never grow past the first
     * few hundred modules.
     */
    val crawlCursors: Flow<Map<String, CrawlCursor>> = read { prefs ->
        decodeCursors(prefs[Keys.cursors])
    }

    suspend fun putCrawlCursor(sourceId: String, cursor: CrawlCursor) = write { prefs ->
        val current = decodeCursors(prefs[Keys.cursors]).toMutableMap()
        current[sourceId] = cursor
        prefs[Keys.cursors] = LenientJson.encodeToString(cursorSerializer, current)
    }

    suspend fun clearCrawlCursors() = write { prefs -> prefs.remove(Keys.cursors) }

    /** Most recent first, deduplicated, capped. Purely a convenience. */
    val recentSearches: Flow<List<String>> = read { prefs ->
        prefs[Keys.recentSearches]?.split(RECENT_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
    }

    suspend fun pushRecentSearch(term: String) = write { prefs ->
        val current = prefs[Keys.recentSearches]?.split(RECENT_SEPARATOR).orEmpty()
        val updated = (listOf(term) + current.filterNot { it.equals(term, ignoreCase = true) })
            .filter { it.isNotBlank() }
            .take(MAX_RECENT_SEARCHES)
        prefs[Keys.recentSearches] = updated.joinToString(RECENT_SEPARATOR)
    }

    suspend fun clearRecentSearches() = write { it.remove(Keys.recentSearches) }

    // ---- library ----------------------------------------------------------

    // Independent snapshots: never prune on source removal, sync, or watch changes.
    val favorites: Flow<List<FavoriteSnapshot>> = read { prefs ->
        FavoritesJson.decode(prefs[Keys.favorites])
    }

    suspend fun toggleFavorite(module: Module) = write { prefs ->
        val current = FavoritesJson.decode(prefs[Keys.favorites])
        prefs[Keys.favorites] = FavoritesJson.encode(
            current.toggleFavorite(module, System.currentTimeMillis()),
        )
    }

    suspend fun importFavorites(incoming: List<FavoriteSnapshot>) = write { prefs ->
        val current = FavoritesJson.decode(prefs[Keys.favorites])
        prefs[Keys.favorites] = FavoritesJson.encode(current.mergeFavorites(incoming))
    }

    /** Modules the user asked to be told about. Update checks only cover these. */
    val trackedUids: Flow<Set<String>> = read { it[Keys.tracked] ?: emptySet() }

    /**
     * The version a module was at when the user started tracking it.
     *
     * Without root there is nothing on the device to compare against, so this
     * stands in as the baseline: anything the repo publishes above it counts as
     * an update. With root, the installed versionCode wins and this is ignored.
     */
    val trackedBaselines: Flow<Map<String, Long>> = read { prefs ->
        decodeMap(prefs[Keys.baselines])
    }

    suspend fun setTracked(uid: String, tracked: Boolean, baselineVersionCode: Long = 0L) =
        write { prefs ->
            val current = prefs[Keys.tracked] ?: emptySet()
            prefs[Keys.tracked] = if (tracked) current + uid else current - uid

            val baselines = decodeMap(prefs[Keys.baselines]).toMutableMap()
            if (tracked) baselines[uid] = baselineVersionCode else baselines.remove(uid)
            prefs[Keys.baselines] = encodeMap(baselines)
        }

    /** Called after a download, so the module stops reporting the same update. */
    suspend fun bumpBaseline(uid: String, versionCode: Long) = write { prefs ->
        val baselines = decodeMap(prefs[Keys.baselines]).toMutableMap()
        baselines[uid] = versionCode
        prefs[Keys.baselines] = encodeMap(baselines)
    }

    val updateRecords: Flow<List<UpdateRecord>> = read { prefs ->
        decodeList(prefs[Keys.updates], UpdateRecord.serializer())
    }

    suspend fun putUpdateRecords(records: List<UpdateRecord>) = write { prefs ->
        prefs[Keys.updates] = encodeList(records, UpdateRecord.serializer())
    }

    suspend fun dismissUpdate(uid: String) = write { prefs ->
        val current = decodeList(prefs[Keys.updates], UpdateRecord.serializer())
        prefs[Keys.updates] = encodeList(
            current.map { if (it.uid == uid) it.copy(dismissed = true) else it },
            UpdateRecord.serializer(),
        )
    }

    // ---- bookkeeping ------------------------------------------------------

    val lastSyncAt: Flow<Long> = read { it[Keys.lastSyncAt] ?: 0L }
    val lastCheckAt: Flow<Long> = read { it[Keys.lastCheckAt] ?: 0L }
    val sortOrder: Flow<SortOrder> = read { prefs ->
        prefs[Keys.sortOrder]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
            ?: SortOrder.RECENT
    }
    val onboarded: Flow<Boolean> = read { it[Keys.onboarded] ?: false }

    suspend fun setLastSyncAt(value: Long) = write { it[Keys.lastSyncAt] = value }
    suspend fun setLastCheckAt(value: Long) = write { it[Keys.lastCheckAt] = value }
    suspend fun setSortOrder(order: SortOrder) = write { it[Keys.sortOrder] = order.name }
    suspend fun setOnboarded(value: Boolean) = write { it[Keys.onboarded] = value }

    // ---- plumbing ---------------------------------------------------------

    private fun <T> read(transform: (Preferences) -> T): Flow<T> =
        context.dataStore.data.map(transform)

    private suspend fun write(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private fun <T> decodeList(
        raw: String?,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        // A settings blob that fails to parse is not worth crashing over; an
        // empty list is recoverable and the next write repairs it.
        return runCatching {
            LenientJson.decodeFromString(ListSerializer(serializer), raw)
        }.getOrDefault(emptyList())
    }

    private companion object {
        /** A character no sane search term contains. */
        const val RECENT_SEPARATOR = "\u001F"
        const val MAX_RECENT_SEARCHES = 8
    }

    private val cursorSerializer =
        MapSerializer(String.serializer(), CrawlCursor.serializer())

    private fun decodeCursors(raw: String?): Map<String, CrawlCursor> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            LenientJson.decodeFromString(cursorSerializer, raw)
        }.getOrDefault(emptyMap())
    }

    private fun decodeMap(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            LenientJson.decodeFromString(MapSerializer(String.serializer(), Long.serializer()), raw)
        }.getOrDefault(emptyMap())
    }

    private fun encodeMap(values: Map<String, Long>): String =
        LenientJson.encodeToString(MapSerializer(String.serializer(), Long.serializer()), values)

    private fun <T> encodeList(
        values: List<T>,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): String = LenientJson.encodeToString(ListSerializer(serializer), values)
}
