package com.jeiel85.moraegyeol.core

/** One garden being raked. [log] is an earlier [Rake.log]. */
class Rake(val garden: Garden, log: String = "") {
    private val path = arrayListOf(garden.start)

    init {
        val old = log.split(',').map { it.toIntOrNull() }
        // A log is used only when it is a stroke that could have been made in this garden.
        val real = old.size == old.toSet().size && old[0] == garden.start && old.all { it != null && it in 0 until garden.w * garden.h && it !in garden.stones } &&
            old.zipWithNext().all { (a, b) -> garden.near(a!!, b!!) }
        if (real) old.drop(1).forEach { path += it!! }
    }

    val cells: List<Int> get() = path
    val head get() = path.last()
    val done get() = path.size == garden.sand
    val log get() = path.joinToString(",")

    /** The rake is asked onto [cell]: 1 when it steps there, -1 when that takes the last step back, 0 when it cannot. */
    fun move(cell: Int): Int {
        if (done) return 0
        if (path.size > 1 && cell == path[path.size - 2]) { path.removeAt(path.lastIndex); return -1 }
        if (cell in 0 until garden.w * garden.h && cell !in garden.stones && cell !in path && garden.near(head, cell)) { path += cell; return 1 }
        return 0
    }

    /** Takes the stroke back to [cell]; false when there is nothing to take back. */
    fun backTo(cell: Int): Boolean {
        val i = path.indexOf(cell)
        if (done || i < 0 || i == path.lastIndex) return false
        while (path.size > i + 1) path.removeAt(path.lastIndex)
        return true
    }

    fun clear() { backTo(garden.start) }

    /** Rakes two more cells the right way, first giving up the part of the stroke that leads nowhere. False when done. */
    fun hint(): Boolean {
        if (done) return false
        // The player's own way is kept when a way on from it is found; otherwise the stroke goes back to the planned one.
        val to = garden.finish(path) ?: garden.solution.also { plan -> while (path.indices.any { path[it] != plan[it] }) path.removeAt(path.lastIndex) }
        repeat(2) { if (path.size < to.size) path += to[path.size] }
        return true
    }
}
