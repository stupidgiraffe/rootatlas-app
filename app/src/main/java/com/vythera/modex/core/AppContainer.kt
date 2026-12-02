package com.vythera.modex.core

import android.content.Context
import com.vythera.modex.core.net.Http
import com.vythera.modex.data.local.CatalogCache
import com.vythera.modex.data.local.ModexStore
import com.vythera.modex.data.repo.CatalogRepository
import com.vythera.modex.domain.UpdateChecker
import com.vythera.modex.install.InstallCoordinator

/**
 * Manual dependency graph.
 *
 * Twelve lines instead of an annotation processor. The app has one graph, one
 * scope, and no test doubles that need injecting, so Hilt would buy nothing
 * here except a codegen step in every build.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val http = Http(appContext.cacheDir)
    val store = ModexStore(appContext)
    val cache = CatalogCache(appContext.filesDir)
    val catalog = CatalogRepository(http, cache, store)
    val updateChecker = UpdateChecker(http, store, catalog)
    val installer = InstallCoordinator(appContext, http)
}
