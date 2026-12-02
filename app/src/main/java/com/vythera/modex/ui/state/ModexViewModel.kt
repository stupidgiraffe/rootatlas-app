package com.vythera.modex.ui.state

import android.app.Application
import android.net.Uri
import com.vythera.modex.domain.FavoriteSnapshot
import com.vythera.modex.domain.FavoritesJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vythera.modex.ModexApp
import com.vythera.modex.core.root.RootAccess
import com.vythera.modex.core.root.RootManager
import com.vythera.modex.data.model.InstalledModule
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.data.model.Skin
import com.vythera.modex.data.model.SortOrder
import com.vythera.modex.data.model.SourceDescriptor
import com.vythera.modex.data.model.SourceFormat
import com.vythera.modex.data.model.ThemeMode
import com.vythera.modex.data.model.UpdateFrequency
import com.vythera.modex.data.model.UpdateRecord
import com.vythera.modex.data.repo.CatalogState
import com.vythera.modex.data.source.BuiltInSources
import com.vythera.modex.domain.CatalogQuery
import com.vythera.modex.download.ModuleDownloader
import com.vythera.modex.install.InstallState
import com.vythera.modex.work.UpdateScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the UI needs about appearance and behaviour, in one object. */
data class Settings(
    val skin: Skin = Skin.GLASS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val reduceGlass: Boolean = false,
    val glassBlur: Float = 24f,
    val glassRefraction: Float = 1f,
    val glassEdge: Float = 1f,
    val reduceMotion: Boolean = false,
    val frequency: UpdateFrequency = UpdateFrequency.DAILY,
    val wifiOnly: Boolean = true,
    val requiresCharging: Boolean = false,
    val notify: Boolean = true,
    val githubToken: String = "",
    val loaded: Boolean = false,
)

/** Transient, one-shot messages for the snackbar. */
data class Toast(val text: String, val id: Long = System.currentTimeMillis())

class ModexViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as ModexApp).container
    private val store = container.store

    val catalog: StateFlow<CatalogState> = container.catalog.state

    val install: StateFlow<InstallState> = container.installer.state

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _query = MutableStateFlow(CatalogQuery())
    val query: StateFlow<CatalogQuery> = _query.asStateFlow()

    private val _toast = MutableStateFlow<Toast?>(null)
    val toast: StateFlow<Toast?> = _toast.asStateFlow()

    private val _installed = MutableStateFlow<List<InstalledModule>>(emptyList())
    val installed: StateFlow<List<InstalledModule>> = _installed.asStateFlow()

    private val _rootAvailable = MutableStateFlow<Boolean?>(null)
    val rootAvailable: StateFlow<Boolean?> = _rootAvailable.asStateFlow()

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    /**
     * Five appearance preferences will not fit in a Triple, and nesting another
     * combine to make them would be worse than naming them.
     */
    private data class Appearance(
        val skin: Skin,
        val theme: ThemeMode,
        val dynamicColor: Boolean,
        val reduceMotion: Boolean,
        val reduceGlass: Boolean,
    )

    private val appearance = combine(
        store.skin,
        store.themeMode,
        store.dynamicColor,
        store.reduceMotion,
        store.reduceGlass,
        ::Appearance,
    )

    val settings: StateFlow<Settings> = combine(
        appearance,
        combine(store.glassBlur, store.glassRefraction, store.glassEdge, ::Triple),
        combine(store.updateFrequency, store.wifiOnly, store.requiresCharging, ::Triple),
        store.notifyOnUpdate,
        store.githubToken,
    ) { look, glass, schedule, notify, token ->
        Settings(
            skin = look.skin,
            theme = look.theme,
            dynamicColor = look.dynamicColor,
            reduceMotion = look.reduceMotion,
            reduceGlass = look.reduceGlass,
            glassBlur = glass.first,
            glassRefraction = glass.second,
            glassEdge = glass.third,
            frequency = schedule.first,
            wifiOnly = schedule.second,
            requiresCharging = schedule.third,
            notify = notify,
            githubToken = token,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val favorites: StateFlow<List<FavoriteSnapshot>> = store.favorites
        .catch { error ->
            if (error is CancellationException) throw error
            _toast.value = Toast("Could not read favorites; saved data was not changed")
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun toggleFavorite(module: Module) = viewModelScope.launch {
        favoriteOperation { store.toggleFavorite(module) }
    }

    // The document picker grants access only to the explicitly selected document.
    fun importFavorites(uri: Uri) = viewModelScope.launch {
        favoriteOperation {
            val incoming = withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        require(output.size() + count <= FavoritesJson.MAX_BYTES) { "Favorites file is too large" }
                        output.write(buffer, 0, count)
                    }
                    val bytes = output.toByteArray()
                    require(bytes.size <= FavoritesJson.MAX_BYTES) { "Favorites file is too large" }
                    FavoritesJson.decode(bytes.toString(Charsets.UTF_8))
                } ?: error("Cannot open favorites file")
            }
            store.importFavorites(incoming)
            _toast.value = Toast("Imported favorites (existing saves kept)")
        }
    }

    fun exportFavorites(uri: Uri) = viewModelScope.launch {
        favoriteOperation {
            // Read persisted data rather than a potentially not-yet-loaded UI state.
            val raw = FavoritesJson.encode(store.favorites.first())
            withContext(Dispatchers.IO) {
                getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                    it.write(raw.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot write favorites file")
            }
            _toast.value = Toast("Exported favorites")
        }
    }

    private suspend fun favoriteOperation(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            _toast.value = Toast("Favorites operation failed: ${error.message ?: "unknown error"}")
        }
    }

    val trackedUids: StateFlow<Set<String>> =
        store.trackedUids.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val updates: StateFlow<List<UpdateRecord>> =
        store.updateRecords.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val enabledSourceIds: StateFlow<Set<String>> =
        store.enabledSourceIds.stateIn(
            viewModelScope, SharingStarted.Eagerly, BuiltInSources.defaultEnabled,
        )

    val customSources: StateFlow<List<SourceDescriptor>> =
        store.customSources.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lastCheckAt: StateFlow<Long> =
        store.lastCheckAt.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    init {
        viewModelScope.launch {
            container.catalog.loadFromCache()
            // Only auto-sync when there is nothing to show. Opening the app to a
            // populated catalog and a spinner over it is worse than opening to a
            // day-old catalog the user can pull to refresh.
            if (container.catalog.state.value.modules.isEmpty()) sync()
            _query.value = _query.value.copy(sort = store.sortOrder.first())
            _recentSearches.value = store.recentSearches.first()
            // Root is deliberately not probed here: asking for su before the
            // user has requested anything pops a permission dialog over a cold
            // start. It happens on the Updates screen or on a first install.
        }
    }

    // ---- catalog ----------------------------------------------------------

    fun sync() = viewModelScope.launch {
        val results = container.catalog.sync()
        val failed = results.filterNot { it.ok }
        if (failed.isNotEmpty() && failed.size < results.size) {
            _toast.value = Toast("${failed.size} of ${results.size} sources failed")
        }
    }

    fun setQuery(text: String) {
        _query.value = _query.value.copy(text = text)
    }

    /** Called when a search is actually committed, not on every keystroke. */
    fun rememberSearch(text: String) = viewModelScope.launch {
        val trimmed = text.trim()
        if (trimmed.length < 2) return@launch
        store.pushRecentSearch(trimmed)
        _recentSearches.value = store.recentSearches.first()
    }

    fun clearRecentSearches() = viewModelScope.launch {
        store.clearRecentSearches()
        _recentSearches.value = emptyList()
    }

    fun toggleKind(kind: ModuleKind) {
        val current = _query.value.kinds
        _query.value = _query.value.copy(
            kinds = if (kind in current) current - kind else current + kind,
        )
    }

    fun toggleSourceFilter(sourceId: String) {
        val current = _query.value.sourceIds
        _query.value = _query.value.copy(
            sourceIds = if (sourceId in current) current - sourceId else current + sourceId,
        )
    }

    fun setVerifiedOnly(value: Boolean) {
        _query.value = _query.value.copy(verifiedOnly = value)
    }

    fun setSort(order: SortOrder) {
        _query.value = _query.value.copy(sort = order)
        viewModelScope.launch { store.setSortOrder(order) }
    }

    fun clearFilters() {
        _query.value = CatalogQuery(sort = _query.value.sort)
    }

    fun module(uid: String): Module? = container.catalog.find(uid)

    // ---- module actions ---------------------------------------------------

    fun toggleTracked(module: Module) = viewModelScope.launch {
        val tracked = module.uid in trackedUids.value
        store.setTracked(module.uid, !tracked, module.versionCode)
        _toast.value = Toast(
            if (tracked) "No longer watching ${module.displayName}"
            else "Watching ${module.displayName} for updates",
        )
    }

    /**
     * Resolves a download if needed, then hands it to the system downloader.
     *
     * GitHub-sourced modules arrive without a URL by design, so the lookup
     * happens here, on the tap that actually needs it.
     */
    fun download(module: Module) = viewModelScope.launch {
        val resolved = container.catalog.resolveDownload(module)
        val id = ModuleDownloader.enqueue(getApplication(), resolved)
        if (id == null) {
            _toast.value = Toast("No downloadable release found for ${resolved.displayName}")
        } else {
            _toast.value = Toast("Downloading ${resolved.displayName}")
            // Taking the download counts as accepting the version, so it stops
            // being reported as an update.
            store.bumpBaseline(resolved.uid, resolved.versionCode)
        }
    }

    // ---- updates ----------------------------------------------------------

    fun checkForUpdates() = viewModelScope.launch {
        _checking.value = true
        try {
            val outcome = container.updateChecker.check()
            _installed.value = outcome.installed
            _rootAvailable.value = outcome.rootUsed || _rootAvailable.value == true
            val fresh = outcome.records.count { !it.dismissed }
            _toast.value = Toast(
                when {
                    outcome.checked == 0 -> "Nothing watched yet — use Watch for updates on a module"
                    fresh == 0 -> "Everything is up to date"
                    fresh == 1 -> "1 update available"
                    else -> "$fresh updates available"
                },
            )
        } finally {
            _checking.value = false
        }
    }

    fun dismissUpdate(uid: String) = viewModelScope.launch { store.dismissUpdate(uid) }

    // ---- install ----------------------------------------------------------

    /**
     * Resolves a download if needed, then installs through the root manager.
     *
     * Falls back to a plain download when there is no manager, so the button
     * still does something useful on an unrooted device.
     */
    fun installModule(module: Module) = viewModelScope.launch {
        val resolved = container.catalog.resolveDownload(module)
        val url = resolved.downloadUrl
        if (url == null) {
            _toast.value = Toast("No downloadable release found for ${resolved.displayName}")
            return@launch
        }

        // Detection happens here rather than on screen entry, so su is only
        // requested once the user has actually asked for something. With no
        // manager, downloading is the honest fallback -- better than opening a
        // console sheet only to say root is missing.
        val manager = container.installer.detectManager()
        _rootAvailable.value = manager.available || _rootAvailable.value == true
        if (!manager.available) {
            download(resolved)
            return@launch
        }

        container.installer.install(resolved, url)
        if (container.installer.state.value.succeeded) {
            store.bumpBaseline(resolved.uid, resolved.versionCode)
        }
    }

    fun detectRootManager() = viewModelScope.launch {
        val manager = container.installer.detectManager()
        _rootAvailable.value = manager.available || _rootAvailable.value == true
    }

    fun rebootDevice() = viewModelScope.launch {
        if (!container.installer.reboot()) {
            _toast.value = Toast("Reboot was refused")
        }
    }

    fun dismissInstall() = container.installer.dismiss()

    val rootManager: RootManager get() = container.installer.state.value.manager

    fun refreshInstalled() = viewModelScope.launch {
        val available = RootAccess.isAvailable()
        _rootAvailable.value = available
        _installed.value = if (available) RootAccess.listInstalledModules() else emptyList()
        if (!available) _toast.value = Toast("Root not available — install detection is off")
    }

    // ---- sources ----------------------------------------------------------

    fun setSourceEnabled(id: String, enabled: Boolean) = viewModelScope.launch {
        store.setSourceEnabled(id, enabled)
        if (enabled) sync()
    }

    /**
     * Adds a user repo.
     *
     * Anything added is parsed as MMRL, which is the closest the ecosystem has
     * to a standard index. The id is derived from the URL so re-adding the same
     * repo is idempotent rather than creating a duplicate.
     */
    fun addSource(name: String, url: String) = viewModelScope.launch {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http")) {
            _toast.value = Toast("That does not look like a URL")
            return@launch
        }
        val descriptor = SourceDescriptor(
            id = "custom-" + trimmed.hashCode().toUInt().toString(16),
            name = name.trim().ifBlank { trimmed.toHttpHost() },
            url = trimmed,
            format = SourceFormat.MMRL,
            blurb = "Added by you",
            builtIn = false,
        )
        store.addCustomSource(descriptor)
        _toast.value = Toast("Added ${descriptor.name}")
        sync()
    }

    fun removeSource(id: String) = viewModelScope.launch {
        store.removeCustomSource(id)
        sync()
    }

    // ---- settings ---------------------------------------------------------

    fun setSkin(skin: Skin) = viewModelScope.launch { store.setSkin(skin) }
    fun setDynamicColor(on: Boolean) = viewModelScope.launch { store.setDynamicColor(on) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { store.setThemeMode(mode) }
    fun setReduceGlass(on: Boolean) = viewModelScope.launch { store.setReduceGlass(on) }
    fun setGlassBlur(value: Float) = viewModelScope.launch { store.setGlassBlur(value) }
    fun setGlassRefraction(v: Float) = viewModelScope.launch { store.setGlassRefraction(v) }
    fun setGlassEdge(value: Float) = viewModelScope.launch { store.setGlassEdge(value) }
    fun setReduceMotion(on: Boolean) = viewModelScope.launch { store.setReduceMotion(on) }
    fun setGithubToken(token: String) = viewModelScope.launch { store.setGithubToken(token) }

    /**
     * Frequency and constraints all rewrite the same unique periodic work, so
     * they share one path that reads the current values back out of the store
     * rather than trusting whatever the caller happened to have on screen.
     */
    fun setUpdateFrequency(frequency: UpdateFrequency) = viewModelScope.launch {
        store.setUpdateFrequency(frequency)
        reschedule()
        _toast.value = Toast(
            if (frequency.isAutomatic) "Checking ${frequency.label.lowercase()}"
            else "Automatic checks off",
        )
    }

    fun setWifiOnly(on: Boolean) = viewModelScope.launch {
        store.setWifiOnly(on)
        reschedule()
    }

    fun setRequiresCharging(on: Boolean) = viewModelScope.launch {
        store.setRequiresCharging(on)
        reschedule()
    }

    fun setNotify(on: Boolean) = viewModelScope.launch { store.setNotifyOnUpdate(on) }

    private suspend fun reschedule() {
        UpdateScheduler.apply(
            context = getApplication(),
            frequency = store.updateFrequency.first(),
            wifiOnly = store.wifiOnly.first(),
            requiresCharging = store.requiresCharging.first(),
        )
    }

    fun clearCache() = viewModelScope.launch {
        container.catalog.clearCache()
        _toast.value = Toast("Cache cleared")
        sync()
    }

    fun cacheBytes(): Long = container.catalog.cacheBytes()

    fun consumeToast() {
        _toast.value = null
    }
}

private fun String.toHttpHost(): String =
    runCatching { java.net.URI(this).host ?: this }.getOrDefault(this)
