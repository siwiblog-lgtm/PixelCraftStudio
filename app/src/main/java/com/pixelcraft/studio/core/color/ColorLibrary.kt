package com.pixelcraft.studio.core.color

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ColorPalette(
    val id: String,
    val name: String,
    val colors: List<Int> = emptyList()
)

/**
 * The user's saved colours: favourites, recently used colours and named
 * palettes. Immutable: every change returns a new library. Functions that can
 * be refused (empty name, limits, unknown id) return null.
 */
@Serializable
data class ColorLibrary(
    val version: Int = 1,
    val favorites: List<Int> = emptyList(),
    val recents: List<Int> = emptyList(),
    val palettes: List<ColorPalette> = emptyList()
) {

    fun addFavorite(argb: Int): ColorLibrary {
        if (argb in favorites) return this
        return copy(favorites = (listOf(argb) + favorites).take(MAX_FAVORITES))
    }

    fun removeFavorite(argb: Int): ColorLibrary =
        copy(favorites = favorites.filter { it != argb })

    /** Most recent first; a colour used again moves to the front. */
    fun addRecent(argb: Int): ColorLibrary =
        copy(recents = (listOf(argb) + recents.filter { it != argb }).take(MAX_RECENTS))

    fun createPalette(id: String, name: String, colors: List<Int> = emptyList()): ColorLibrary? {
        val clean = cleanName(name) ?: return null
        if (id.isBlank() || palettes.any { it.id == id } || palettes.size >= MAX_PALETTES) return null
        val unique = colors.distinct().take(MAX_COLORS_PER_PALETTE)
        return copy(palettes = palettes + ColorPalette(id, clean, unique))
    }

    fun renamePalette(id: String, name: String): ColorLibrary? {
        val clean = cleanName(name) ?: return null
        if (palettes.none { it.id == id }) return null
        return copy(palettes = palettes.map { if (it.id == id) it.copy(name = clean) else it })
    }

    fun addToPalette(id: String, argb: Int): ColorLibrary? {
        val palette = palettes.firstOrNull { it.id == id } ?: return null
        if (argb in palette.colors || palette.colors.size >= MAX_COLORS_PER_PALETTE) return null
        return copy(
            palettes = palettes.map { if (it.id == id) it.copy(colors = it.colors + argb) else it }
        )
    }

    fun removeFromPalette(id: String, argb: Int): ColorLibrary = copy(
        palettes = palettes.map {
            if (it.id == id) it.copy(colors = it.colors.filter { c -> c != argb }) else it
        }
    )

    fun deletePalette(id: String): ColorLibrary =
        copy(palettes = palettes.filter { it.id != id })

    companion object {
        const val MAX_FAVORITES = 60
        const val MAX_RECENTS = 12
        const val MAX_PALETTES = 30
        const val MAX_COLORS_PER_PALETTE = 32
        const val MAX_PROJECT_COLORS = 32
        const val MAX_NAME = 40

        private fun cleanName(name: String): String? {
            val clean = name.trim().take(MAX_NAME).trim()
            return clean.ifEmpty { null }
        }
    }
}

/** JSON encoding of the library. Unknown fields are ignored; corrupt text gives a failure. */
object ColorLibraryCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(library: ColorLibrary): String =
        json.encodeToString(ColorLibrary.serializer(), library)

    fun decode(text: String): Result<ColorLibrary> =
        runCatching { json.decodeFromString(ColorLibrary.serializer(), text) }
}
