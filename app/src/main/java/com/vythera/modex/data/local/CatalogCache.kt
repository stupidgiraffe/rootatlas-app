package com.vythera.modex.data.local

import com.vythera.modex.core.util.LenientJson
import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.SourceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class CatalogSnapshot(
    val modules: List<Module> = emptyList(),
    val statuses: List<SourceStatus> = emptyList(),
    val savedAt: Long = 0L,
) {
    val isEmpty: Boolean get() = modules.isEmpty()
}

/**
 * The scraped catalog, on disk.
 *
 * A few thousand modules is far too much for DataStore (which rewrites its
 * whole file on every edit) but trivially small as one JSON document, so the
 * catalog gets its own file and DataStore keeps the settings it is good at.
 *
 * Writes go to a temp file and are renamed into place: a sync killed halfway
 * through leaves the previous catalog intact rather than a truncated one, which
 * matters because the app opens straight into whatever this returns.
 */
class CatalogCache(filesDir: File) {

    private val dir = File(filesDir, "catalog").apply { mkdirs() }
    private val file = File(dir, "catalog.json")
    private val temp = File(dir, "catalog.json.tmp")

    suspend fun load(): CatalogSnapshot = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext CatalogSnapshot()
        runCatching {
            LenientJson.decodeFromString(CatalogSnapshot.serializer(), file.readText())
        }.getOrElse {
            // A cache written by an older schema is not an error worth
            // surfacing — drop it and let the next sync repopulate.
            file.delete()
            CatalogSnapshot()
        }
    }

    suspend fun save(snapshot: CatalogSnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            temp.writeText(LenientJson.encodeToString(CatalogSnapshot.serializer(), snapshot))
            if (file.exists()) file.delete()
            temp.renameTo(file)
        }
        Unit
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        file.delete()
        temp.delete()
        Unit
    }

    fun sizeBytes(): Long = if (file.exists()) file.length() else 0L
}
