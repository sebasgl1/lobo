package io.github.sebasgl1.lobo

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------- Ilustraciones de los roles ----------

private val artCache = HashMap<Role, List<Pair<RoleArtData.Part, Path>>>()

private fun artFor(r: Role) = artCache.getOrPut(r) {
    RoleArtData.parts[r].orEmpty().map { it to PathParser().parsePathString(it.d).toPath() }
}

/** Ilustración de cada rol (hechas con Gemini; tools/gemini_a_app.py las recorta). */
private fun roleImage(r: Role): Int = when (r) {
    Role.LOBO -> R.drawable.rol_lobo
    Role.ALDEANO -> R.drawable.rol_aldeano
    Role.VIDENTE -> R.drawable.rol_vidente
    Role.DOCTOR -> R.drawable.rol_doctor
    Role.CAZADOR -> R.drawable.rol_cazador
    Role.TESTIGO -> R.drawable.rol_testigo
    Role.SABOTEADOR -> R.drawable.rol_saboteador
    Role.BUFON -> R.drawable.rol_bufon
}

/** Medallón redondo con la ilustración del rol y un aro de su color. */
@Composable
fun RoleArt(role: Role, size: Dp, modifier: Modifier = Modifier, ring: Boolean = true) {
    val accent = roleColor(role)
    Box(modifier.size(size).semantics { contentDescription = role.label }, contentAlignment = Alignment.Center) {
        Image(
            painterResource(roleImage(role)), null,
            Modifier.fillMaxSize().clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        if (ring) Box(Modifier.fillMaxSize().border(BorderStroke(size * 0.025f, accent), CircleShape))
    }
}

/** Versión vectorial anterior (sin imágenes), por si se necesita un rol sin ilustración. */
@Composable
fun RoleArtVector(role: Role, size: Dp, modifier: Modifier = Modifier, ring: Boolean = true) {
    val accent = roleColor(role)
    val parts = remember(role) { artFor(role) }
    Canvas(modifier.size(size).semantics { contentDescription = role.label }) {
        val r = this.size.minDimension / 2f
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), Ink), center = center, radius = r), r * 0.96f)
        if (ring) drawCircle(accent, r * 0.96f, style = Stroke(r * 0.05f))
        val s = this.size.minDimension / 100f
        translate((this.size.width - 100 * s) / 2f, (this.size.height - 100 * s) / 2f) {
            scale(s, s, pivot = Offset.Zero) {
                parts.forEach { (p, path) ->
                    val c = when (p.tone) {
                        RoleArtData.Tone.FG -> Moon
                        RoleArtData.Tone.MOON -> Moon.copy(alpha = 0.22f)
                        RoleArtData.Tone.ACCENT -> accent
                        RoleArtData.Tone.DARK -> Ink
                    }
                    if (p.stroke > 0f) drawPath(path, c, style = Stroke(p.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    else drawPath(path, c)
                }
            }
        }
    }
}

// ---------- Cielo animado ----------

enum class Sky { NIGHT, DAY, WOLVES, TOWN }

fun skyFor(s: Screen, winner: Team?): Sky = when (s) {
    is Screen.Dawn, Screen.Day, Screen.Vote, Screen.TieSelect, is Screen.TieVote, Screen.Accuse,
    is Screen.Defense, is Screen.FinalVote, is Screen.VoteLog, is Screen.Eliminated, Screen.Hunter -> Sky.DAY
    Screen.End -> if (winner == Team.LOBOS) Sky.WOLVES else Sky.TOWN
    else -> Sky.NIGHT
}

/** Pantallas con la esquina de arriba a la derecha libre: ahí el sol o la luna no tapan textos. */
fun skyCornerFree(s: Screen) = when (s) {
    Screen.Home, is Screen.NightPass, is Screen.NarratorNight, is Screen.Dawn, is Screen.Defense, is Screen.Eliminated, Screen.End -> true
    else -> false
}

/** Avisos de la pantalla al cielo: si hay texto donde van el sol o la luna, se esconden. */
class SkyCover {
    var scrolled by mutableStateOf(false)
    var content by mutableStateOf(false)
    val covered get() = scrolled || content
}

val LocalSkyCover = compositionLocalOf { SkyCover() }

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float)

/**
 * Fondo de toda la app: de noche, estrellas que titilan, luna y alguna estrella fugaz;
 * de día, un amanecer cálido. Al final, luna roja si ganan los lobos o sol si gana el pueblo.
 */
@Composable
fun SkyBackground(sky: Sky, modifier: Modifier = Modifier, clear: Boolean = true) {
    // Sol y luna: completos si no hay texto encima; si no, solo queda un resplandor suave
    val disc by animateFloatAsState(if (clear) 1f else 0f, tween(500), label = "disc")
    val day by animateFloatAsState(if (sky == Sky.DAY || sky == Sky.TOWN) 1f else 0f, tween(1800), label = "day")
    val blood by animateFloatAsState(if (sky == Sky.WOLVES) 1f else 0f, tween(1800), label = "blood")
    val t by rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 1f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    val stars = remember {
        val rnd = Random(7)
        List(70) { Star(rnd.nextFloat(), rnd.nextFloat() * 0.75f, 0.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat() * 6.28f, 0.6f + rnd.nextFloat() * 1.8f) }
    }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        val sec = t * 60f
        // Degradado del cielo
        val top = lerp(lerp(Color(0xFF06071A), Color(0xFF2C2350), day), Color(0xFF2A0710), blood)
        val mid = lerp(lerp(Color(0xFF0B0D22), Color(0xFF231A3A), day), Color(0xFF180A18), blood)
        drawRect(Brush.verticalGradient(listOf(top, mid, Ink), 0f, h))
        // Resplandor del amanecer (abajo a la derecha)
        if (day > 0f) drawCircle(
            Brush.radialGradient(listOf(HunterColor.copy(alpha = 0.22f * day), Color.Transparent), Offset(w * 0.85f, h * 0.18f), w * 0.9f),
            w * 0.9f, Offset(w * 0.85f, h * 0.18f),
        )
        // Estrellas
        val starAlpha = 1f - day
        if (starAlpha > 0.01f) stars.forEach { st ->
            val tw = 0.55f + 0.45f * sin(sec * st.speed + st.phase)
            drawCircle(Color.White.copy(alpha = (0.15f + 0.6f * tw) * starAlpha), st.r * density / 2f, Offset(st.x * w, st.y * h))
        }
        // Estrella fugaz: una cada ~12 s, dura 1 s
        val cycle = sec % 12f
        if (cycle < 1f && starAlpha > 0.5f) {
            val k = (sec / 12f).toInt()
            val rnd = Random(k)
            val sx = w * (0.2f + 0.6f * rnd.nextFloat()); val sy = h * (0.05f + 0.25f * rnd.nextFloat())
            val len = w * 0.25f
            val p = cycle
            val hx = sx + len * p; val hy = sy + len * 0.45f * p
            drawLine(
                Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.8f * (1f - p))), Offset(hx - len * 0.3f, hy - len * 0.135f), Offset(hx, hy)),
                Offset(hx - len * 0.3f, hy - len * 0.135f), Offset(hx, hy), strokeWidth = 2f * density / 1.5f, cap = StrokeCap.Round,
            )
        }
        // Luna (blanca o roja) que se va cuando amanece
        val moonA = 1f - day
        if (moonA > 0.01f) {
            val mc = Offset(w * 0.78f, h * 0.11f)
            val mr = w * 0.085f
            val moonColor = lerp(Moon, Color(0xFFFF6B5A), blood)
            drawCircle(Brush.radialGradient(listOf(moonColor.copy(alpha = (0.1f + 0.15f * disc) * moonA), Color.Transparent), mc, mr * 3.2f), mr * 3.2f, mc)
            drawCircle(moonColor.copy(alpha = 0.9f * moonA * disc), mr, mc)
            // Cráteres
            drawCircle(Color.Black.copy(alpha = 0.07f * moonA * disc), mr * 0.22f, Offset(mc.x - mr * 0.3f, mc.y - mr * 0.2f))
            drawCircle(Color.Black.copy(alpha = 0.06f * moonA * disc), mr * 0.14f, Offset(mc.x + mr * 0.35f, mc.y + mr * 0.3f))
        }
        // Sol (cuando gana el pueblo y de día, bajo y suave)
        if (day > 0.01f) {
            val sc = Offset(w * 0.82f, h * 0.12f)
            val sr = w * 0.07f
            rotate(sec * 6f, sc) {
                for (i in 0 until 12) {
                    val a = (i / 12f) * 2f * PI.toFloat()
                    drawLine(Gold.copy(alpha = 0.35f * day * disc), Offset(sc.x + cos(a) * sr * 1.3f, sc.y + sin(a) * sr * 1.3f),
                        Offset(sc.x + cos(a) * sr * 1.75f, sc.y + sin(a) * sr * 1.75f), strokeWidth = 2.5f * density / 1.5f, cap = StrokeCap.Round)
                }
            }
            drawCircle(Gold.copy(alpha = 0.85f * day * disc), sr, sc)
        }
        // Colinas y pinos del pueblo, abajo
        val hill = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.93f)
            cubicTo(w * 0.25f, h * 0.89f, w * 0.45f, h * 0.95f, w * 0.7f, h * 0.91f)
            cubicTo(w * 0.85f, h * 0.89f, w * 0.95f, h * 0.92f, w, h * 0.9f)
            lineTo(w, h); close()
        }
        drawPath(hill, Color(0xFF080917).copy(alpha = 0.9f))
        val trees = listOf(0.08f to 0.93f, 0.14f to 0.925f, 0.62f to 0.915f, 0.9f to 0.905f, 0.95f to 0.9f)
        trees.forEach { (x, y) ->
            val tx = w * x; val ty = h * y; val th = h * 0.045f
            drawPath(Path().apply { moveTo(tx, ty - th); lineTo(tx + th * 0.35f, ty); lineTo(tx - th * 0.35f, ty); close() }, Color(0xFF080917))
        }
    }
}

// ---------- Fiesta del final ----------

private class Bit(val x: Float, val delay: Float, val speed: Float, val drift: Float, val size: Float, val color: Color, val spin: Float)

/** Lluvia de confeti (pueblo) o de chispas rojas (lobos) durante unos segundos al terminar la partida. */
@Composable
fun Celebration(wolves: Boolean, modifier: Modifier = Modifier) {
    val bits = remember(wolves) {
        val rnd = Random(if (wolves) 3 else 5)
        val palette = if (wolves) listOf(WolfColor, Color(0xFFFF8A5A), Color(0xFFB0303A), Moon)
            else listOf(Gold, VillageColor, DoctorColor, SeerColor, HunterColor, Moon)
        List(80) { Bit(rnd.nextFloat(), rnd.nextFloat() * 1.5f, 0.25f + rnd.nextFloat() * 0.35f, rnd.nextFloat() * 2f - 1f, 4f + rnd.nextFloat() * 6f, palette[rnd.nextInt(palette.size)], rnd.nextFloat() * 720f - 360f) }
    }
    val progress = rememberProgress()
    Canvas(modifier.fillMaxSize()) {
        val sec = progress.value * 6f
        bits.forEach { b ->
            val life = sec - b.delay
            if (life <= 0f) return@forEach
            val y = -20f + life * b.speed * size.height
            if (y > size.height + 20f) return@forEach
            val x = b.x * size.width + sin(life * 2f + b.x * 10f) * 24f * b.drift * density
            val fade = (1f - (sec / 6f)).coerceIn(0f, 1f).let { if (sec < 5f) 1f else it * 6f }
            rotate(b.spin * life, Offset(x, y)) {
                if (wolves) drawCircle(b.color.copy(alpha = 0.85f * fade), b.size * density / 3f, Offset(x, y))
                else drawRect(b.color.copy(alpha = 0.9f * fade), Offset(x - b.size, y - b.size / 2f), androidx.compose.ui.geometry.Size(b.size * 2f, b.size))
            }
        }
    }
}

@Composable
private fun rememberProgress(): androidx.compose.runtime.State<Float> {
    val anim = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { anim.animateTo(1f, tween(6000, easing = LinearEasing)) }
    return anim.asState()
}
