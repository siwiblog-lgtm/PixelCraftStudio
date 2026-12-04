package com.pixelcraft.studio.core.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorLibraryTest {

    private fun color(i: Int) = 0xFF000000.toInt() or i

    @Test
    fun favorites_newestFirstWithoutDuplicates() {
        val library = ColorLibrary().addFavorite(color(1)).addFavorite(color(2)).addFavorite(color(1))
        assertEquals(listOf(color(2), color(1)), library.favorites)
    }

    @Test
    fun favorites_areLimited() {
        var library = ColorLibrary()
        for (i in 1..ColorLibrary.MAX_FAVORITES + 5) library = library.addFavorite(color(i))

        assertEquals(ColorLibrary.MAX_FAVORITES, library.favorites.size)
        assertEquals(color(ColorLibrary.MAX_FAVORITES + 5), library.favorites.first())
    }

    @Test
    fun favorites_canBeRemoved() {
        val library = ColorLibrary().addFavorite(color(1)).addFavorite(color(2)).removeFavorite(color(1))
        assertEquals(listOf(color(2)), library.favorites)
    }

    @Test
    fun recents_moveAColourUsedAgainToTheFront() {
        val library = ColorLibrary().addRecent(color(1)).addRecent(color(2)).addRecent(color(1))
        assertEquals(listOf(color(1), color(2)), library.recents)
    }

    @Test
    fun recents_areLimited() {
        var library = ColorLibrary()
        for (i in 1..ColorLibrary.MAX_RECENTS + 4) library = library.addRecent(color(i))
        assertEquals(ColorLibrary.MAX_RECENTS, library.recents.size)
    }

    @Test
    fun createPalette_trimsTheNameAndRejectsInvalidInput() {
        val library = ColorLibrary()

        assertNull(library.createPalette("a", "   "))
        assertNull(library.createPalette("", "Name"))

        val created = library.createPalette("a", "  Summer  ")
        assertNotNull(created)
        assertEquals("Summer", created!!.palettes.single().name)

        assertNull(created.createPalette("a", "Again"))
    }

    @Test
    fun createPalette_removesDuplicateColours() {
        val library = ColorLibrary().createPalette("a", "P", listOf(color(1), color(1), color(2)))
        assertEquals(listOf(color(1), color(2)), library!!.palettes.single().colors)
    }

    @Test
    fun palette_addRemoveRenameDelete() {
        var library = ColorLibrary().createPalette("a", "One")!!

        library = library.addToPalette("a", color(5))!!
        assertNull(library.addToPalette("a", color(5)))
        assertNull(library.addToPalette("missing", color(5)))
        assertEquals(listOf(color(5)), library.palettes.single().colors)

        library = library.renamePalette("a", "Two")!!
        assertEquals("Two", library.palettes.single().name)
        assertNull(library.renamePalette("a", ""))

        library = library.removeFromPalette("a", color(5))
        assertTrue(library.palettes.single().colors.isEmpty())

        library = library.deletePalette("a")
        assertTrue(library.palettes.isEmpty())
    }

    @Test
    fun palette_limitsAreEnforced() {
        var library = ColorLibrary()
        for (i in 1..ColorLibrary.MAX_PALETTES) library = library.createPalette("p$i", "P$i")!!
        assertNull(library.createPalette("extra", "Extra"))

        var palette = ColorLibrary().createPalette("a", "Full")!!
        for (i in 1..ColorLibrary.MAX_COLORS_PER_PALETTE) palette = palette.addToPalette("a", color(i))!!
        assertNull(palette.addToPalette("a", color(999)))
    }

    @Test
    fun codec_roundTripKeepsEverything() {
        val library = ColorLibrary()
            .addFavorite(color(7))
            .addRecent(0x80123456.toInt())
            .createPalette("a", "Mine", listOf(color(1), color(2)))!!

        val decoded = ColorLibraryCodec.decode(ColorLibraryCodec.encode(library)).getOrThrow()
        assertEquals(library, decoded)
    }

    @Test
    fun codec_ignoresUnknownFieldsAndRejectsCorruptText() {
        val withExtra = ColorLibraryCodec.encode(ColorLibrary().addFavorite(color(3)))
            .replaceFirst("{", "{\"future\":1,")
        assertEquals(listOf(color(3)), ColorLibraryCodec.decode(withExtra).getOrThrow().favorites)

        assertTrue(ColorLibraryCodec.decode("{not json").isFailure)
        assertTrue(ColorLibraryCodec.decode("").isFailure)
    }
}
