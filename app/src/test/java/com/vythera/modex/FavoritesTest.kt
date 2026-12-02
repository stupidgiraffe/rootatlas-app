package com.vythera.modex

import com.vythera.modex.data.model.Module
import com.vythera.modex.data.model.ModuleKind
import com.vythera.modex.domain.CatalogQuery
import com.vythera.modex.domain.FavoriteSnapshot
import com.vythera.modex.domain.FavoritesJson
import com.vythera.modex.domain.favoriteKey
import com.vythera.modex.domain.mergeFavorites
import com.vythera.modex.domain.queryFavorites
import com.vythera.modex.domain.toggleFavorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FavoritesTest {
    private val upstream = Module(
        uid = "curated:network-tools",
        moduleId = "network-tools",
        name = "Network Tools",
        author = "Example Author",
        description = "A DNS logging utility",
        kind = ModuleKind.KERNELSU,
        sourceId = "curated",
        homepage = "https://github.com/example/network-tools",
        verified = true,
    )
    private val mirror = upstream.copy(
        uid = "search:example/network-tools",
        sourceId = "search",
        homepage = "http://www.github.com/Example/Network-Tools.git/",
    )
    private val fork = mirror.copy(
        uid = "search:fork/network-tools",
        homepage = "https://github.com/fork/network-tools",
    )

    @Test
    fun `same project across feeds shares a key but a fork remains a separate favorite`() {
        assertEquals(favoriteKey(upstream), favoriteKey(mirror))
        assertNotEquals(favoriteKey(upstream), favoriteKey(fork))
        val saved = emptyList<FavoriteSnapshot>().toggleFavorite(upstream, 10).toggleFavorite(fork, 20)
        assertEquals(listOf(FavoriteSnapshot(fork, 20)), saved.toggleFavorite(mirror, 30))
    }

    @Test
    fun `saved snapshots round trip and can be searched without a live catalog`() {
        val saved = listOf(FavoriteSnapshot(upstream, 10), FavoriteSnapshot(fork, 20))
        val restored = FavoritesJson.decode(FavoritesJson.encode(saved))
        assertEquals(saved, restored)
        assertEquals(saved, restored.queryFavorites(CatalogQuery(text = "example DNS")))
        assertEquals(listOf(saved.last()), restored.queryFavorites(CatalogQuery(
            text = "logging",
            kinds = setOf(ModuleKind.KERNELSU),
            sourceIds = setOf("search"),
        )))
        assertEquals(emptyList<FavoriteSnapshot>(), restored.queryFavorites(CatalogQuery(text = "unrelated")))
    }

    @Test
    fun `import preserves local snapshots and is idempotent`() {
        val local = listOf(FavoriteSnapshot(upstream, 10))
        val incoming = listOf(FavoriteSnapshot(mirror, 11), FavoriteSnapshot(fork, 20))
        val merged = local.mergeFavorites(incoming)
        assertEquals(local + incoming.last(), merged)
        assertEquals(merged, merged.mergeFavorites(incoming))
    }

    @Test
    fun `unknown format versions are rejected instead of clearing saves`() {
        val saved = FavoritesJson.encode(listOf(FavoriteSnapshot(upstream, 10)))
        assertThrows(IllegalArgumentException::class.java) {
            FavoritesJson.decode(saved.replace("\"version\":1,", "\"version\":2,"))
        }
    }
}
