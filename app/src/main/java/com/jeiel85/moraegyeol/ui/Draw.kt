package com.jeiel85.moraegyeol.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.moraegyeol.core.Garden
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The light a garden lies in. */
class Hour(val name: String, sand: Long, light: Long, groove: Long, ground: Long, ink: Long) {
    val sand = Color(sand); val light = Color(light); val groove = Color(groove); val ground = Color(ground); val ink = Color(ink)
}
val HOURS = listOf(
    Hour("아침", 0xFFE6DCC6, 0xFFF7F0DF, 0xFFB5A584, 0xFFF3EEE4, 0xFF3A342B),
    Hour("한낮", 0xFFEDE3C8, 0xFFFFF9E6, 0xFFBDAC85, 0xFF2C3830, 0xFFEEF3EB),
    Hour("노을", 0xFFEBCDB0, 0xFFFBE4CC, 0xFFBB9076, 0xFF3E282A, 0xFFF8E9DE),
    Hour("달밤", 0xFFAAB6C8, 0xFFD5DEEC, 0xFF74819A, 0xFF1A2230, 0xFFE4EAF4),
)
val Garden.hour get() = HOURS[(number - 1) % HOURS.size]
private val WOOD = Color(0xFF6B4F3A)

/** A rounded line through [points]: straight inside a cell, bending where the stroke turns. */
fun furrow(points: List<Offset>) = Path().apply {
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.lastIndex) { val to = (points[i] + points[i + 1]) / 2f; quadraticTo(points[i].x, points[i].y, to.x, to.y) }
    lineTo(points.last().x + .01f, points.last().y)
}

private fun blob(centre: Offset, r: Float, random: Random) = Path().apply {
    val n = 9
    val p = List(n) { val a = (2 * PI * it / n).toFloat() + random.nextFloat() * .3f; val far = r * (.82f + random.nextFloat() * .36f); centre + Offset(cos(a) * far, sin(a) * far * .86f) }
    fun mid(i: Int) = (p[i % n] + p[(i + 1) % n]) / 2f
    moveTo(mid(0).x, mid(0).y)
    for (i in 1..n) quadraticTo(p[i % n].x, p[i % n].y, mid(i).x, mid(i).y)
    close()
}

private fun DrawScope.stone(g: Garden, i: Int, at: Offset, c: Float) {
    val hour = g.hour; val random = Random(g.number * 131 + i); val moss = random.nextInt(3) == 0
    // The rings a gardener rakes around every stone.
    for (r in listOf(.45f, .37f)) drawCircle(hour.groove.copy(alpha = .6f), c * r, at, style = Stroke(c * .035f))
    val shape = blob(at, c * (.24f + random.nextFloat() * .05f), random)
    drawPath(Path().apply { addPath(shape, Offset(c * .035f, c * .06f)) }, Color.Black.copy(alpha = .28f))
    val (lit, dark) = if (moss) Color(0xFF8DAE63) to Color(0xFF3C5E33) else Color(0xFFA5A49C) to Color(0xFF4C4C47)
    drawPath(shape, Brush.linearGradient(listOf(lit, dark), at - Offset(c * .25f, c * .25f), at + Offset(c * .25f, c * .25f)))
    if (moss) repeat(7) { drawCircle(Color(0xFFB7D184).copy(alpha = .7f), c * .018f, at + Offset(random.nextFloat() - .5f, random.nextFloat() - .6f) * (c * .3f)) }
    else drawPath(blob(at - Offset(c * .06f, c * .08f), c * .09f, random), Color.White.copy(alpha = .22f))
}

/** The whole garden: frame, sand, the stroke raked so far through [cells], and the stones. [tip] is where the rake is now. */
fun DrawScope.garden(g: Garden, origin: Offset, c: Float, cells: List<Int>, tip: Offset?, glow: Float) {
    val hour = g.hour; val size = Size(g.w * c, g.h * c)
    fun at(i: Int) = origin + Offset((i % g.w + .5f) * c, (i / g.w + .5f) * c)
    fun board(grow: Float, color: Color, shift: Offset = Offset.Zero) =
        drawRoundRect(color, origin - Offset(grow, grow) + shift, Size(size.width + 2 * grow, size.height + 2 * grow), CornerRadius(c * .16f + grow))
    board(c * .17f, Color.Black.copy(alpha = .22f), Offset(0f, c * .07f)); board(c * .17f, WOOD); board(c * .1f, lerp(WOOD, Color.Black, .25f)); board(c * .06f, hour.sand)
    val random = Random(g.number)
    repeat(g.w * g.h * 5) { drawCircle(hour.groove.copy(alpha = .28f), c * .012f, origin + Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)) }

    val points = cells.mapTo(ArrayList()) { at(it) }
    if (tip != null) points[points.lastIndex] = tip
    val line = furrow(points)
    for ((width, color) in listOf(.84f to hour.groove.copy(alpha = .7f), .70f to hour.light, .52f to hour.groove.copy(alpha = .7f), .38f to hour.light, .20f to hour.groove.copy(alpha = .7f), .07f to hour.light))
        drawPath(line, color, style = Stroke(c * width, cap = StrokeCap.Round, join = StrokeJoin.Round))

    val raked = cells.toHashSet()
    for (i in 0 until g.w * g.h) if (i in g.stones) stone(g, i, at(i), c) else if (i !in raked) drawCircle(hour.groove.copy(alpha = .55f), c * .04f, at(i))
    drawCircle(WOOD.copy(alpha = .55f), c * .1f, at(g.start))
    if (glow > 0) board(c * .06f, Color(0xFFFFDF9E).copy(alpha = .17f * glow))
}

/** A finished garden as a picture, for the album. */
fun portrait(g: Garden, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val c = side * .8f / maxOf(g.w, g.h)
        garden(g, center - Offset(g.w * c / 2, g.h * c / 2), c, g.solution, null, .6f)
    }
}
