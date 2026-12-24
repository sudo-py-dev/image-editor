package io.github.sudopydev.imageeditor.edit

/** Undo and redo. While a finger moves a slider, [live] shows the change, and [done] makes it one step. */
data class History(
    private val saved: Edit = Edit(),
    private val past: List<Edit> = emptyList(),
    private val future: List<Edit> = emptyList(),
    private val moving: Edit? = null
) {
    val now: Edit get() = moving ?: saved
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun live(edit: Edit) = copy(moving = edit)

    fun done(edit: Edit = now): History = if (edit == saved) copy(moving = null) else History(edit, (past + saved).takeLast(MOST))

    fun undo(): History = if (canUndo) History(past.last(), past.dropLast(1), listOf(saved) + future) else this

    fun redo(): History = if (canRedo) History(future.first(), past + saved, future.drop(1)) else this

    private companion object {
        const val MOST = 100
    }
}
