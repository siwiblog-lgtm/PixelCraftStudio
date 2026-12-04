package com.pixelcraft.studio.core.color

import android.content.Context
import java.io.File

/**
 * Keeps the colour library in one small JSON file in the app's private
 * storage. Writes go through a temporary file, so a crash while saving never
 * leaves a half-written library. A corrupt file is copied to a .bak file
 * before an empty library is used.
 */
class ColorLibraryStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    fun load(): ColorLibrary {
        if (!file.exists()) return ColorLibrary()
        val result = try {
            ColorLibraryCodec.decode(file.readText())
        } catch (e: Exception) {
            Result.failure(e)
        }
        return result.getOrElse {
            runCatching { file.copyTo(File(file.parentFile, "$FILE_NAME.bak"), overwrite = true) }
            ColorLibrary()
        }
    }

    fun save(library: ColorLibrary) {
        val temp = File(file.parentFile, "$FILE_NAME.tmp")
        temp.writeText(ColorLibraryCodec.encode(library))
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    private companion object {
        const val FILE_NAME = "color_library.json"
    }
}
