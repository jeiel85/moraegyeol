package com.jeiel85.moraegyeol.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.moraegyeol.core.Garden
import com.jeiel85.moraegyeol.core.Rake
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("garden", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val rake = remember(number) { Rake(Garden(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) HOURS[0] else rake.garden.hour
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (rake.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(rake, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("garden", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("흐트러졌던 마음도 한 줄이 됐어요.", "천천히 쓸어도 괜찮아요.", "돌은 그대로 두고 돌아가면 돼요.", "끊기지 않고 여기까지 왔어요.", "오늘의 결이 고르게 남았어요.")

private class Petal(var at: Offset, val speed: Offset, var life: Float, val size: Float, val turn: Float)

@Composable
private fun Play(rake: Rake, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val g = rake.garden; val hour = g.hour
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var glow by remember { mutableFloatStateOf(if (rake.done) 1f else 0f) }
    var finished by remember { mutableStateOf(rake.done) }
    var tip by remember { mutableStateOf(Offset.Unspecified) }
    val petals = remember { ArrayList<Petal>() }

    fun changed(step: Int) {
        version++; save(rake.log)
        if (step > 0) { sound.step(rake.cells.size); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } else sound.back()
        if (rake.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(gap, bar, w * .58f, h - bar) else Rect(gap, bar + gap, w - gap, h - 210 * px)
        // A split screen can be lower than the bars; the garden is then small, never of no size.
        val c = minOf(area.width / g.w, area.height / g.h, 110 * px).coerceAtLeast(6 * px)
        val origin = area.center - Offset(g.w * c / 2, g.h * c / 2)
        fun centre(i: Int) = origin + Offset((i % g.w + .5f) * c, (i / g.w + .5f) * c)
        fun cellAt(p: Offset): Int? { val x = floor((p.x - origin.x) / c).toInt(); val y = floor((p.y - origin.y) / c).toInt(); return if (x in 0 until g.w && y in 0 until g.h) x + y * g.w else null }
        /** Rakes toward the cell under the finger, a step at a time. Returns how many steps that took. */
        fun follow(p: Offset): Int {
            val cell = cellAt(p) ?: return 0; var steps = 0
            while (steps < 8 && cell != rake.head) {
                val head = rake.head; val dx = cell % g.w - head % g.w; val dy = cell / g.w - head / g.w
                val along = head + dx.sign; val across = head + dy.sign * g.w
                var step = rake.move(if (abs(dx) >= abs(dy)) along else across)
                if (step == 0 && dx != 0 && dy != 0) step = rake.move(if (abs(dx) >= abs(dy)) across else along)
                if (step == 0) break
                steps++; changed(step)
            }
            return steps
        }

        val goal by rememberUpdatedState(if (version >= 0) centre(rake.head) else Offset.Zero)
        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t; time += dt
                tip = if (tip == Offset.Unspecified) goal else tip + (goal - tip) * (dt * 18f).coerceAtMost(1f)
                glow += ((if (finished) 1f else 0f) - glow) * (dt * 1.6f).coerceAtMost(1f)
                petals.removeAll { p -> p.at += p.speed * dt; p.life -= dt * .16f; p.life <= 0 }
                if (finished && petals.size < 22 && Random.nextFloat() < dt * 4) petals += Petal(Offset(Random.nextFloat() * w, -12 * px), Offset((Random.nextFloat() - .3f) * 46 * px, (46 + Random.nextFloat() * 50) * px), 1f, (4 + Random.nextFloat() * 4) * px, Random.nextFloat() * 180f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${g.number}번째 정원, 모래를 다 쓸었어요"; else -> "모래 ${g.sand}칸 중 ${rake.cells.size}칸을 쓸었어요" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                down.consume(); var far = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) far = true
                    if (far) follow(change.position)
                    change.consume()
                    if (!change.pressed) break
                }
                // A tap on the stroke takes it back to there; a tap beside the rake is one step.
                if (!far) cellAt(down.position)?.let { if (rake.backTo(it)) changed(-1) else if (g.near(rake.head, it)) follow(down.position) }
            }
        }) {
            time; version
            garden(g, origin, c, rake.cells, tip.takeIf { it != Offset.Unspecified }, glow)
            if (!finished && tip != Offset.Unspecified) {
                val beat = .5f + .5f * sin(time * 3f); val wood = Color(0xFF6B4F3A)
                drawCircle(wood.copy(alpha = .3f * (1 - beat)), c * (.2f + .16f * beat), tip); drawCircle(wood, c * .15f, tip); drawCircle(hour.light, c * .06f, tip)
            }
            for (p in petals) withTransform({ rotate(p.turn + p.life * 300f, p.at) }) { drawOval(Color(0xFFF7C4CF).copy(alpha = (p.life * 4).coerceAtMost(.9f)), p.at - Offset(p.size, p.size * .6f), Size(p.size * 2, p.size * 1.2f)) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${g.number}번째 정원", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            Text(hour.name, Modifier.weight(1f).padding(start = 10.dp), color = hour.ink)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", hour.ink, setSound)
            Tool(Icons.Outlined.GridView, "가꾼 정원 보기", hour.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (g.number < 3) "모래를 한 번에 끊지 않고 쓸어 주세요" else if (g.number < 6) "온 길을 되짚으면 지워져요" else "", Modifier.weight(1f).padding(start = 4.dp), color = hour.ink)
            Tool(Icons.Outlined.Refresh, "처음부터 다시 쓸기", hour.ink) { if (rake.cells.size > 1) { rake.clear(); changed(-1) } }
            Tool(Icons.Outlined.Lightbulb, "두 칸 쓸어 주기", hour.ink) { if (rake.hint()) changed(1) }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("모래 ${g.sand}칸,\n한 줄로 이어졌어요", color = hour.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[g.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = hour.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(hour.ink, hour.ground)) { Text("다음 정원으로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Hour, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 가꾼 정원이\n없어요" else "고요해진 정원\n${done}곳", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Garden, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Garden(i).let { it to portrait(it) } } }
            val light = card?.first?.hour ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 정원" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Hour) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
