package com.pixelcraft.studio.design

/** Replaces the project's colour palette. Undo restores the previous palette. */
class SetPaletteCommand(private val colors: List<Int>) : DesignCommand {
    override fun execute(document: DesignDocument): CommandResult {
        if (document.palette == colors) return CommandResult(document, null)
        return CommandResult(
            document.copy(palette = colors),
            SetPaletteCommand(document.palette)
        )
    }
}
