package com.jeiel85.moraegyeol.core

import kotlin.math.abs
import kotlin.random.Random

/** Garden [number]: sand to rake in one stroke around the stones. The number seeds it, so it is the same for everyone. */
class Garden(val number: Int) {
    val w: Int
    val h: Int
    val stones: Set<Int>
    /** One way to rake all of it; the stroke always begins on its first cell. */
    val solution: List<Int>
    val start get() = solution[0]
    val sand get() = w * h - stones.size

    init {
        val size = SIZES[((number - 1) / 3).coerceAtMost(SIZES.lastIndex)]
        w = size.first; h = size.second
        val random = Random(number * 7919L + 3)
        var found: Pair<Set<Int>, List<Int>>? = null
        // Stones first, then a stroke around them; most throws of the stones leave a corner cut off, so throw again.
        while (found == null) {
            val rocks = generateSequence { random.nextInt(w * h) }.distinct().take(random.nextInt(1 + w * h / 12, 2 + w * h / 6)).toSet()
            found = walk(rocks, random)?.let { rocks to it }
        }
        stones = found.first; solution = found.second
    }

    fun near(a: Int, b: Int) = (a % w == b % w && abs(a / w - b / w) == 1) || (a / w == b / w && abs(a % w - b % w) == 1)
    /** The sand cells next to [i]. */
    fun around(i: Int) = around(i, stones)
    private fun around(i: Int, rocks: Set<Int>) = buildList { if (i % w > 0) add(i - 1); if (i % w < w - 1) add(i + 1); if (i >= w) add(i - w); if (i < w * (h - 1)) add(i + w) }.filter { it !in rocks }

    /** A stroke over every free cell, always turning to the neighbour with the fewest ways out; null when it gets stuck. */
    private fun walk(rocks: Set<Int>, random: Random): List<Int>? {
        val free = (0 until w * h).filter { it !in rocks }
        val path = arrayListOf(free.random(random)); val seen = hashSetOf(path[0])
        while (true) {
            val next = around(path.last(), rocks).filter { it !in seen }.shuffled(random).minByOrNull { n -> around(n, rocks).count { it !in seen } } ?: break
            path += next; seen += next
        }
        return path.takeIf { it.size == free.size }
    }

    /** A way to rake the rest after [path], or null when there is none or it is too hard to find. */
    fun finish(path: List<Int>): List<Int>? {
        val seen = BooleanArray(w * h); path.forEach { seen[it] = true }
        val out = ArrayList(path); var budget = 20_000
        fun go(): Boolean {
            if (out.size == sand) return true
            if (budget-- <= 0) return false
            for (n in around(out.last()).filter { !seen[it] }.sortedBy { c -> around(c).count { !seen[it] } }) {
                seen[n] = true; out += n
                if (go()) return true
                out.removeAt(out.lastIndex); seen[n] = false
            }
            return false
        }
        return if (go()) out else null
    }

    private companion object { val SIZES = listOf(4 to 4, 4 to 5, 5 to 5, 5 to 6, 5 to 7, 6 to 7, 6 to 8) }
}
