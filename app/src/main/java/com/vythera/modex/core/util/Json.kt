package com.vythera.modex.core.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lenient accessors for scraped JSON.
 *
 * Module indexes are community-maintained and disagree with themselves: the
 * Magisk update protocol documents versionCode as an int but plenty of modules
 * publish it as `"27"`, sizes arrive as ints or floats, and optional keys come
 * and go between repos. Everything here degrades to null rather than throwing,
 * so one malformed entry costs one module instead of the whole sync.
 */
val LenientJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
    explicitNulls = false
}

fun JsonElement?.obj(): JsonObject? = this as? JsonObject

fun JsonElement?.arr(): JsonArray? = this as? JsonArray

fun JsonObject?.child(key: String): JsonElement? = this?.get(key)

fun JsonElement?.str(): String? {
    val primitive = this as? JsonPrimitive ?: return null
    if (primitive.content == "null") return null
    return primitive.content.takeIf { it.isNotBlank() }
}

fun JsonObject?.string(key: String): String? = this?.get(key).str()

fun JsonElement?.long(): Long? = str()?.let { text ->
    text.toLongOrNull() ?: text.toDoubleOrNull()?.toLong()
}

fun JsonObject?.long(key: String): Long? = this?.get(key).long()

fun JsonObject?.int(key: String): Int? = long(key)?.toInt()

fun JsonObject?.bool(key: String): Boolean? =
    (this?.get(key) as? JsonPrimitive)?.booleanOrNull

fun JsonObject?.strings(key: String): List<String> =
    this?.get(key).arr()?.mapNotNull { it.str() }.orEmpty()

/**
 * Timestamps show up as seconds, milliseconds, or floating-point seconds
 * depending on the repo. Normalises everything to epoch millis.
 */
fun JsonObject?.epochMillis(key: String): Long {
    val raw = this?.get(key).str()?.toDoubleOrNull() ?: return 0L
    if (raw <= 0.0) return 0L
    // Anything below this is far too small to be milliseconds, so treat as seconds.
    return if (raw < 100_000_000_000.0) (raw * 1000).toLong() else raw.toLong()
}
