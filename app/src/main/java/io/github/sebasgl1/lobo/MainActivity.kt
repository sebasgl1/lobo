package io.github.sebasgl1.lobo

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import android.content.Intent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

class MainActivity : ComponentActivity() {
    private lateinit var game: Game
    private lateinit var fx: SoundFx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        game = Game(applicationContext)
        fx = SoundFx(applicationContext)
        setContent { LoboTheme { App(game, fx) } }
    }

    override fun onStart() {
        super.onStart()
        if (::fx.isInitialized) fx.resume()
    }

    // Guarda la partida por si Android cierra la app en segundo plano, y pausa el sonido
    override fun onStop() {
        super.onStop()
        game.saveState()
        fx.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        fx.release()
    }
}

/** Sonidos y voz del narrador, para las pantallas que los necesitan. */
val LocalFx = staticCompositionLocalOf<SoundFx?> { null }

/** Sonido de fondo según la etapa del juego. */
fun ambienceFor(s: Screen): Amb = when (s) {
    is Screen.NightPass, is Screen.NightAct, is Screen.NarratorNight -> Amb.NOCHE
    is Screen.Dawn, Screen.Day, Screen.Vote, Screen.TieSelect, is Screen.TieVote, Screen.Accuse,
    is Screen.Defense, is Screen.FinalVote, is Screen.VoteLog, is Screen.Eliminated, Screen.Hunter -> Amb.MERCADO
    else -> Amb.HOGUERA
}

/** Pantallas donde no va el botón flotante de sonido: las secretas (para no tapar nada) y Configuración, que tiene su propio interruptor. */
fun isPrivate(s: Screen) = s is Screen.Reveal || s is Screen.NightPass || s is Screen.NightAct || s is Screen.Setup || s is Screen.NarratorNight

/** Durante la partida: oculta los botones de Android y mantiene la pantalla encendida. */
@Composable
fun GameMode(active: Boolean) {
    val view = LocalView.current
    LaunchedEffect(active) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(window, view)
        if (active) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
        view.keepScreenOn = active
    }
}

/** Vibración y sonido cuando se acaba el tiempo de discusión. */
fun buzz(ctx: Context) {
    runCatching {
        ctx.getSystemService(Vibrator::class.java)
            ?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 500), -1))
    }
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 900)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 1300)
    }
}

@OptIn(ExperimentalLayoutApi::class)
val StableInsets: WindowInsets
    @Composable get() = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.ime)

@Composable
fun App(game: Game, fx: SoundFx) {
    var askQuit by remember { mutableStateOf(false) }
    val s = game.screen
    val sky = remember(s) { SkyCover() }
    // Al salir de la partida se borra la guardada
    LaunchedEffect(s) { if (!game.inGame) game.saveState() }
    GameMode(active = s !is Screen.Home && s !is Screen.HowTo && s !is Screen.Setup && s !is Screen.Stats)

    // Sonidos: fondo según la etapa y efectos al llegar a ciertas pantallas
    LaunchedEffect(game.sound) { fx.enabled = game.sound }
    LaunchedEffect(ambienceFor(s), game.sound) { fx.ambience(if (game.sound) ambienceFor(s) else Amb.NINGUNO) }
    LaunchedEffect(s) {
        val m = game.match
        when (s) {
            is Screen.Dawn -> when {
                s.deaths.isNotEmpty() -> fx.fx(Fx.AULLIDO)
                s.saved -> fx.alive()
                else -> fx.fx(Fx.PAJAROS)
            }
            is Screen.Eliminated -> when (s.cause) {
                Cause.CAZADOR -> fx.fx(Fx.FLECHA)
                Cause.VOTO -> fx.fx(Fx.CAMPANA)
                else -> {}
            }
            Screen.End -> fx.fx(if (m?.winner == Team.LOBOS) Fx.MANADA else Fx.CAMPANAS)
            else -> {}
        }
        // Modo narrador: la voz lee en voz alta lo que pasó (después del efecto de sonido)
        val voz = game.narration(s)
        if (voz != null) {
            delay(
                when {
                    game.fastNarrator -> 0L
                    s is Screen.Dawn && s.saved && s.deaths.isEmpty() -> 3300L
                    s is Screen.Dawn || s is Screen.Eliminated || s is Screen.End -> 2200L
                    else -> 600L
                }
            )
            fx.say(voz, game.fastNarrator)
        }
    }

    BackHandler(enabled = s !is Screen.Home) {
        when {
            game.inGame -> askQuit = true
            else -> game.screen = Screen.Home
        }
    }

    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * if (game.bigText) 1.2f else 1f),
        LocalFx provides fx,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SkyBackground(skyFor(s, game.match?.winner), clear = skyCornerFree(s) && !sky.covered)
        Box(Modifier.fillMaxSize().windowInsetsPadding(StableInsets)) {
            // En tablets y celulares acostados el contenido no se estira de lado a lado
            AnimatedContent(
                targetState = s, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen",
                modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 640.dp).fillMaxSize(),
            ) { screen ->
                // La pantalla que se está yendo ya no manda sobre el cielo
                val leaving = remember { SkyCover() }
                CompositionLocalProvider(LocalSkyCover provides if (screen == s) sky else leaving) {
                when (screen) {
                    Screen.Home -> HomeScreen(game)
                    Screen.HowTo -> HowToScreen(game)
                    Screen.Stats -> StatsScreen(game)
                    Screen.Setup -> SetupScreen(game)
                    is Screen.Reveal -> RevealScreen(game, screen)
                    is Screen.NightPass -> NightPassScreen(game, screen.turn)
                    is Screen.NightAct -> NightActScreen(game, screen.turn)
                    is Screen.Dawn -> DawnScreen(game, screen)
                    Screen.Hunter -> HunterScreen(game)
                    Screen.Day -> DayScreen(game)
                    Screen.Vote -> VoteScreen(game)
                    Screen.TieSelect -> TieSelectScreen(game)
                    is Screen.TieVote -> TieVoteScreen(game, screen.candidates)
                    is Screen.Eliminated -> EliminatedScreen(game, screen)
                    Screen.End -> EndScreen(game)
                    Screen.Accuse -> AccuseScreen(game)
                    is Screen.Defense -> DefenseScreen(game, screen)
                    is Screen.FinalVote -> FinalVoteScreen(game, screen.candidates)
                    is Screen.VoteLog -> VoteLogScreen(game, screen)
                    Screen.NarratorReady -> NarratorReadyScreen(game)
                    is Screen.NarratorNight -> NarratorNightScreen(game, screen.step)
                }
                }
            }
            if (s == Screen.End) game.match?.winner?.let { Celebration(wolves = it == Team.LOBOS) }
            if (!isPrivate(s)) {
                TextButton(
                    onClick = { game.sound = !game.sound; game.saveConfig() },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).testTag("sound-toggle")
                        .semantics { contentDescription = if (game.sound) "Silenciar sonidos" else "Activar sonidos" },
                ) { Text(if (game.sound) "🔊" else "🔇", fontSize = 20.sp, modifier = Modifier.clearAndSetSemantics { }) }
            }
        }
        }
    }

    if (askQuit) {
        AlertDialog(
            onDismissRequest = { askQuit = false },
            title = { Text("¿Salir de la partida?") },
            text = { Text("Se pierde la partida en curso.") },
            confirmButton = { TextButton(onClick = { askQuit = false; game.screen = Screen.Setup }) { Text("Salir") } },
            dismissButton = { TextButton(onClick = { askQuit = false }) { Text("Seguir jugando") } },
        )
    }
}

// ---------- Piezas comunes ----------

@Composable
fun Page(
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    val cover = LocalSkyCover.current
    val limit = with(LocalDensity.current) { 12.dp.toPx() }
    LaunchedEffect(cover) { snapshotFlow { state.value > limit }.collect { cover.scrolled = it } }
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(state) else Modifier)
                .padding(horizontal = 22.dp, vertical = 18.dp),
            content = content,
        )
        if (bottom != null) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp), content = bottom)
        }
    }
}

@Composable
fun BigButton(text: String, enabled: Boolean = true, color: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Ink),
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) { Text(text, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/**
 * Título de una pantalla. Deja libre la esquina de arriba a la derecha, donde va el botón de sonido,
 * para que un título largo (o con letra grande) no quede debajo del botón.
 */
@Composable
fun ScreenTitle(text: String, size: Int = 26) {
    Text(text, fontSize = size.sp, fontWeight = FontWeight.Bold, lineHeight = (size + 6).sp, modifier = Modifier.padding(end = 44.dp))
}

/** Encabezado de un rol: ilustración pequeña y el nombre en su color. */
@Composable
fun RoleHeader(role: Role, title: String = role.label) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoleArt(role, 48.dp)
        Spacer(Modifier.width(12.dp))
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Black, color = roleColor(role))
    }
}

/** Resultado de la Vidente. */
/** Lo que descubre la Vidente con narrador (los demás tienen los ojos cerrados). */
@Composable
fun SeerCard(m: Match, r: SeerResult, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp)).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Sin Luna clara solo se sabe que no es lobo: nada de dibujar un Aldeano, que puede ser otro rol
            if (r.exact || r.isWolf) RoleArt(if (r.exact) r.role else Role.LOBO, 96.dp) else Text("🙂", fontSize = 72.sp)
            Spacer(Modifier.height(10.dp))
            Text(m.names[r.target], fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text(if (r.isWolf) "ES LOBO" else "no es lobo", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                color = if (r.isWolf) WolfColor else VillageColor)
            if (r.exact) Text("🌕 Es ${r.role.label}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = roleColor(r.role))
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text.uppercase(), fontSize = 12.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
    )
}

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, textAlign = align, modifier = modifier)
}

@Composable
fun SwitchRow(title: String, desc: String, checked: Boolean, tag: String? = null, role: Role? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(start = if (role != null) 10.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (role != null) {
            RoleArt(role, 40.dp, ring = checked)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp)
            if (desc.isNotEmpty()) Muted(desc, Modifier.padding(top = 2.dp))
        }
        Switch(checked = checked, onCheckedChange = onChange, modifier = if (tag != null) Modifier.testTag(tag) else Modifier)
    }
}

/**
 * Tarjeta con el nombre de un jugador para escoger. La elegida se marca con un borde y un tono suave, no con
 * un fondo brillante: de noche, un destello de luz se nota aunque los demás tengan los ojos cerrados.
 */
@Composable
fun PlayerCard(name: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(shape)
            .background(if (selected) Moon.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface)
            .border(2.dp, if (selected) Moon else Color.Transparent, shape)
            .testTag(tag).clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, fontSize = 19.sp, color = if (selected) Moon else MaterialTheme.colorScheme.onBackground,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        Text("✓", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (selected) Moon else Color.Transparent,
            modifier = Modifier.clearAndSetSemantics { })
    }
}

/** El rol en los turnos de noche pasando el celular: igual para todos, para que el color o el dibujo no delaten desde lejos. */
@Composable
fun QuietRoleChip(r: Role) {
    Box(Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(99.dp)).padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(r.label, color = Moon, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun RoleChip(r: Role) {
    Row(Modifier.background(roleColor(r).copy(alpha = 0.18f), RoundedCornerShape(99.dp)).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RoleArt(r, 26.dp, ring = false)
        Spacer(Modifier.width(6.dp))
        Text(r.label, color = roleColor(r), fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

fun roleDescription(r: Role) = when (r) {
    Role.LOBO -> "Cada noche, con tu manada, escoges a quién atacar. De día, disimula."
    Role.ALDEANO -> "No tienes poderes. Escucha, sospecha y vota bien de día."
    Role.VIDENTE -> "Cada noche descubres si alguien es lobo o no."
    Role.DOCTOR -> "Cada noche proteges a alguien. No puedes repetir dos noches seguidas."
    Role.CAZADOR -> "Si mueres, te llevas a alguien contigo."
    Role.TESTIGO -> "Eres un aldeano que ve cosas: algunas noches el narrador te despierta y ves a dos personas. Una de ellas es lobo."
    Role.SABOTEADOR -> "Estás del lado de los lobos, pero ellos no lo saben. La Vidente te ve como inocente. Ayúdalos sin que te descubran: ganas si ganan los lobos."
    Role.BUFON -> "Ganas si el pueblo te elimina en una votación. Haz que sospechen de ti… sin que se note que lo buscas. Si te matan de noche, pierdes."
}

/** Al salir de una pantalla con campo de texto, cierra el teclado para que no aplaste la siguiente pantalla. */
@Composable
fun HideKeyboardOnExit() {
    val kb = LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) { onDispose { kb?.hide() } }
}

// ---------- Inicio ----------

@Composable
fun HomeScreen(game: Game) {
    @Suppress("UNUSED_VARIABLE") val refresh = game.version
    val hasStats = remember(refresh) { game.loadStats().isNotEmpty() || game.loadSession().second.isNotEmpty() }
    Page(scroll = false, bottom = {
        BigButton("Jugar") { game.screen = Screen.Setup }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("📖 Cómo jugar", Modifier.weight(1f)) { game.screen = Screen.HowTo }
            if (hasStats) GhostButton("📊 Estadísticas", Modifier.weight(1f)) { game.screen = Screen.Stats }
        }
    }) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            RoleArt(Role.LOBO, 150.dp)
            Spacer(Modifier.height(14.dp))
            Text("Lobo", fontSize = 48.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            Spacer(Modifier.height(6.dp))
            Muted("El pueblo duerme… pero no todos.", align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            UpdateButton()
        }
    }
}

// ---------- Actualizaciones ----------

private sealed class Upd {
    data object Idle : Upd()
    data object Checking : Upd()
    data object UpToDate : Upd()
    data class Available(val info: UpdateInfo, val patch: PatchInfo?) : Upd()
    data class Downloading(val progress: Float, val patch: Boolean) : Upd()
    data class Ready(val apk: java.io.File, val name: String) : Upd()
    data class Failed(val msg: String) : Upd()
}

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_000_000.0).replace('.', ',')

/** "Buscar actualización": descarga solo lo que cambió (o la app completa si no hay parche) y la instala. */
@Composable
fun UpdateButton() {
    val ctx = LocalContext.current
    val updater = remember { Updater(ctx.applicationContext) }
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf<Upd>(Upd.Idle) }

    TextButton(onClick = {
        st = Upd.Checking
        scope.launch {
            st = runCatching { updater.check() }.fold(
                onSuccess = { info -> if (info == null) Upd.UpToDate else Upd.Available(info, updater.patchFor(info)) },
                onFailure = { Upd.Failed("No se pudo revisar. ¿Hay internet?") },
            )
        }
    }, modifier = Modifier.testTag("update-check")) {
        Text("v${updater.versionName} · Buscar actualización", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }

    val s = st
    if (s == Upd.Idle) return
    val close = { st = Upd.Idle }
    AlertDialog(
        onDismissRequest = { if (s !is Upd.Downloading && s != Upd.Checking) close() },
        title = {
            Text(
                when (s) {
                    Upd.Checking -> "Buscando…"
                    Upd.UpToDate -> "Estás al día"
                    is Upd.Available -> "Versión ${s.info.versionName} disponible"
                    is Upd.Downloading -> if (s.patch) "Descargando lo que cambió…" else "Descargando…"
                    is Upd.Ready -> "Lista para instalar"
                    is Upd.Failed -> "Algo falló"
                    Upd.Idle -> ""
                }
            )
        },
        text = {
            Column {
                when (s) {
                    Upd.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    Upd.UpToDate -> Text("Ya tienes la última versión (v${updater.versionName}).")
                    is Upd.Available -> {
                        if (s.info.notes.isNotBlank()) {
                            Text("Novedades:", fontWeight = FontWeight.Bold)
                            Text(s.info.notes, fontSize = 14.sp, modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(
                            if (s.patch != null) "Descarga: ${mb(s.patch.size)} (solo lo que cambió, en vez de ${mb(s.info.apkSize)})"
                            else "Descarga: ${mb(s.info.apkSize)} (la app completa)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    is Upd.Downloading -> {
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("${(s.progress * 100).toInt()} %")
                    }
                    is Upd.Ready -> Text(
                        if (updater.canInstall()) "Android te pedirá confirmar la instalación. Tu partida guardada se conserva."
                        else "Primero permite que Lobo instale actualizaciones (solo se pide una vez) y vuelve aquí."
                    )
                    is Upd.Failed -> Text(s.msg)
                    Upd.Idle -> {}
                }
            }
        },
        confirmButton = {
            when (s) {
                is Upd.Available -> TextButton(onClick = {
                    st = Upd.Downloading(0f, s.patch != null)
                    scope.launch {
                        st = runCatching {
                            updater.prepare(s.info) { p -> st = Upd.Downloading(p, s.patch != null) }
                        }.fold(
                            onSuccess = { Upd.Ready(it, s.info.versionName) },
                            onFailure = { Upd.Failed(it.message ?: "No se pudo descargar. Intenta de nuevo.") },
                        )
                    }
                }) { Text("Actualizar") }
                is Upd.Ready -> {
                    if (updater.canInstall()) TextButton(onClick = { runCatching { updater.install(s.apk) } }) { Text("Instalar") }
                    else TextButton(onClick = { runCatching { updater.askInstallPermission() } }) { Text("Dar permiso") }
                }
                Upd.UpToDate, is Upd.Failed -> TextButton(onClick = close) { Text("Listo") }
                else -> {}
            }
        },
        dismissButton = {
            when (s) {
                is Upd.Available, is Upd.Ready -> TextButton(onClick = close) { Text("Ahora no") }
                else -> {}
            }
        },
    )
}

/** Una regla de "Cómo jugar"; si tiene rol, se muestra con su ilustración. */
private data class Rule(val title: String, val text: String, val role: Role? = null)

private val howTo: List<Pair<String, List<Rule>>> = listOf(
    "Básico" to listOf(
        Rule("🎯 El objetivo", "El pueblo gana si elimina a todos los lobos. Los lobos ganan si llegan a ser tantos como los demás."),
        Rule("1. Repartir", "Cada uno mantiene presionado para ver su rol en secreto. Los lobos ven quién es su manada."),
        Rule("2. La noche", "El celular pasa de mano en mano. TODOS tocan un nombre, así nadie sabe quién tiene poder. Cada turno dura lo mismo."),
        Rule("3. El día", "La app cuenta qué pasó. Discutan y voten a quién eliminar. Si empatan, votan de nuevo entre los empatados; si vuelven a empatar, nadie muere."),
        Rule("🗣️ Ronda de acusación", "Antes de votar, la app hace 3-2-1 y todos señalan a su sospechoso. Los dos más señalados se defienden 30 segundos cada uno y se vota solo entre ellos. Si fue clarísimo, escojan a una sola persona: también se defiende antes de votar."),
        Rule("🕵️ Cómo encontrar al lobo", "Miren a quién matan los lobos (suelen ir por quien los acusa). Si nadie murió, el Doctor acertó. La Vidente sabe la verdad, pero si lo dice muy pronto la matan. Cuando cae un lobo, revisen quién lo defendió. Quien nunca acusa a nadie también es sospechoso."),
    ),
    "Roles" to listOf(
        Rule("Lobos", "Escogen a quién atacar. El siguiente lobo ve lo que propuso su compañero. Si no coinciden, la app decide al azar entre las propuestas.", Role.LOBO),
        Rule("Aldeanos", "Tocan de quién sospechan. No cambia nada, pero al final se ve lo que pensaba el pueblo.", Role.ALDEANO),
        Rule("Vidente", "Descubre si alguien es lobo o no.", Role.VIDENTE),
        Rule("Doctor", "Protege a alguien. Si es la víctima, se salva. No puede repetir dos noches seguidas y solo puede protegerse a sí mismo una vez.", Role.DOCTOR),
        Rule("Cazador", "Si muere, de noche o por votación, se lleva a alguien más.", Role.CAZADOR),
        Rule("Bufón (opcional)", "Gana si el pueblo lo elimina en una votación; la partida sigue sin él. Si lo matan de noche o lo dispara el cazador, pierde. Cuidado con votar al que parece demasiado culpable.", Role.BUFON),
        Rule("Saboteador (Modo Historia)", "Desde 7 jugadores. Juega con los lobos, pero ellos no saben quién es, y la Vidente lo ve como inocente. Gana si ganan los lobos. Que alguien salga 'inocente' no lo libra de sospecha.", Role.SABOTEADOR),
        Rule("Testigo (Modo Historia)", "Desde la segunda noche, algunas noches un aldeano es testigo: ve a dos personas y una de ellas es lobo. Con narrador es un rol fijo. Si dos dicen ser el Testigo, uno miente.", Role.TESTIGO),
    ),
    "Historia" to listOf(
        Rule("📖 La escena del crimen", "Cada mañana la app cuenta quiénes estuvieron cerca del crimen: 3 personas, o 4 si son 7 jugadores o más. Al menos uno es lobo… pero los lobos escogen a un inocente para incriminarlo, que también aparece."),
        Rule("🕯️ El testigo", "Desde la segunda noche, algunas noches un aldeano es testigo: ve a dos personas y una de ellas es lobo. Nadie más lo sabe. Ojo: a veces el inocente que vio también sale en la escena, así que no basta con cruzar nombres."),
        Rule("💰 Comprar al testigo (opcional)", "Una vez por partida, los lobos pueden comprar al próximo testigo: verá a dos inocentes."),
        Rule("📱 Dos nombres por turno", "Pasando el celular, en Historia todos tocan dos nombres: los lobos, a quién atacan y a quién incriminan; los demás, además de lo suyo, en quién confían (no cambia nada). Así nadie se delata por demorarse más, y cada turno dura un poco más."),
        Rule("🧩 Cruzar pistas", "Comparen la escena con lo que dice el testigo y con la Vidente. Quien aparece en varias pistas es el más sospechoso, pero recuerden: hay un inocente incriminado y puede haber testigos falsos."),
    ),
    "Narrador" to listOf(
        Rule("🎙️ Modo narrador", "El celular queda en el centro de la mesa y una voz hace de narrador, como en el juego de siempre: todos cierran los ojos y solo abre los ojos el rol que llaman, que toca su elección en la pantalla. Sirve con Clásico y con Historia."),
        Rule("🤫 Para no delatarse", "El narrador llama a todos los roles aunque ya hayan muerto, y cada turno dura parecido. Mientras sea de noche, golpeen suavemente la mesa con los dedos para tapar los toques en la pantalla."),
        Rule("🕯️ Testigo con narrador", "En Modo Historia con narrador, el testigo es un rol fijo: algunas noches el narrador lo despierta y le muestra a dos personas, una es lobo. Si dos dicen ser el Testigo, uno miente."),
    ),
    "Opciones" to listOf(
        Rule("🌙 Eventos de la noche", "Desde la segunda noche, a veces pasa algo especial y se anuncia a todos. Ayudan a los lobos: 🌫️ Niebla (la Vidente no ve), 🩸 Luna de sangre (el Doctor no protege) y ⛈️ Tormenta (al otro día no se vota). Ayudan al pueblo: 🌑 Luna nueva (los lobos no atacan), 🐺 Aullidos (se sabe cuántos lobos quedan), 🌕 Luna clara (la Vidente ve el rol exacto) y 🕊️ Paloma blanca (señala a un inocente)."),
        Rule("🏆 Jugar por puntos", "Cada partida suma al marcador de la sesión: ganar, sobrevivir y las buenas jugadas dan puntos. El marcador se ve al final de cada partida y en Estadísticas."),
        Rule("⚖️ Balance", "El reparto recomendado de cada modo se escogió simulando miles de partidas por cada número de jugadores, para que pueblo y lobos ganen más o menos la mitad de las veces. En Modo Historia también se ajustan la escena, el testigo y el Saboteador."),
    ),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HowToScreen(game: Game) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Page(bottom = { BigButton("Entendido") { game.screen = Screen.Home } }) {
        ScreenTitle("Cómo jugar", 30)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            howTo.forEachIndexed { i, (name, _) ->
                FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(name) })
            }
        }
        Spacer(Modifier.height(6.dp))
        howTo[tab].second.forEach { r ->
            Card(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(Modifier.padding(16.dp)) {
                    if (r.role != null) {
                        RoleArt(r.role, 56.dp)
                        Spacer(Modifier.width(14.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(r.title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = r.role?.let { roleColor(it) } ?: Color.Unspecified)
                        Spacer(Modifier.height(4.dp))
                        Muted(r.text)
                    }
                }
            }
        }
    }
}

// ---------- Configuración ----------

@Composable
fun SetupScreen(game: Game) {
    HideKeyboardOnExit()
    var input by remember { mutableStateOf("") }
    var more by rememberSaveable { mutableStateOf(false) }
    val error = game.setupError()
    val add = { if (game.addName(input)) input = "" }
    val taken = game.nameTaken(input)
    val n = game.names.size

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("setup-list"), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 18.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Nueva partida", fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { game.screen = Screen.Home }) { Text("Inicio") }
                }
                GroupsHeader(game)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it.take(20) }, placeholder = { Text("Nombre") }, singleLine = true, isError = taken,
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                    )
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = add, enabled = input.isNotBlank() && !taken, modifier = Modifier.height(56.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(contentColor = Ink)) { Text("Agregar") }
                }
                if (taken) Text("Ya hay alguien con ese nombre", color = MaterialTheme.colorScheme.error, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                val ideas = game.suggestions(input)
                if (ideas.isNotEmpty()) {
                    Muted("Toca un nombre para agregarlo", Modifier.padding(start = 4.dp, top = 8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ideas.forEach { nm ->
                            AssistChip(onClick = { if (game.addName(nm)) input = "" }, label = { Text("+ $nm") },
                                modifier = Modifier.testTag("known-$nm").semantics { contentDescription = "Agregar a $nm" })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            itemsIndexed(game.names, key = { _, nm -> nm }) { i, nm ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${i + 1}", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp))
                    Text(nm, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { game.moveName(i, i - 1) }, enabled = i > 0,
                        modifier = Modifier.semantics { contentDescription = "Subir a $nm" }) { Text("▲", modifier = Modifier.clearAndSetSemantics { }) }
                    TextButton(onClick = { game.removeName(nm) }, modifier = Modifier.semantics { contentDescription = "Quitar a $nm" }) {
                        Text("✕", color = WolfColor, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
            }
            item {
                SectionTitle("Modo de juego")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !game.story, onClick = { game.changeStory(false) },
                        label = { Text("🌙 Clásico") }, modifier = Modifier.testTag("mode-classic"))
                    FilterChip(selected = game.story, onClick = { game.changeStory(true) },
                        label = { Text("📖 Historia") }, modifier = Modifier.testTag("mode-story"))
                }
                Muted(
                    if (game.story) "Cada mañana hay una escena del crimen con sospechosos, los lobos incriminan a un inocente y algunos aldeanos son testigos."
                    else "El juego tradicional: solo lo que pasa y lo que dice cada uno.",
                    Modifier.padding(top = 6.dp),
                )
                if (game.story) {
                    Spacer(Modifier.height(6.dp))
                    Muted(
                        "🔎 Escena del crimen con ${Rules.sceneSize(n)} sospechosos" +
                            if (n >= 7) " (con 7 o más jugadores hay uno más para que no sea tan fácil)" else "",
                        Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                    // Testigos: el texto y las opciones van en la misma tarjeta
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                            .padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RoleArt(Role.TESTIGO, 40.dp, ring = game.witnessEvery > 0)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Testigos", fontSize = 16.sp)
                                Muted(
                                    (if (game.narrator) "Con narrador es un rol fijo: el Testigo ve a dos personas; una es lobo."
                                    else "Un aldeano ve a dos personas; una es lobo.") +
                                        " Empieza la 2ª noche, y a veces el inocente que ve también sale en la escena. Recomendado: noche por medio."
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 52.dp, top = 4.dp)) {
                            listOf(1 to "Cada noche", 2 to "Noche por medio", 0 to "No").forEach { (v, l) ->
                                FilterChip(selected = game.witnessEvery == v, onClick = { game.witnessEvery = v; game.saveConfig() }, label = { Text(l) })
                            }
                        }
                    }
                    SwitchRow(
                        "Saboteador",
                        "Aliado secreto de los lobos: ellos no saben quién es y la Vidente lo ve inocente. Recomendado desde 7 jugadores",
                        game.saboteador, tag = "saboteador", role = Role.SABOTEADOR,
                    ) { game.saboteador = it; game.saveConfig() }
                    if (game.witnessEvery > 0) SwitchRow("💰 Los lobos pueden comprar un testigo", "Una vez por partida, el próximo testigo ve a dos inocentes", game.corruption) { game.corruption = it; game.saveConfig() }
                    if (!game.narrator) {
                        SwitchRow("🗳️ Sospechas anónimas", "Cada mañana se muestra de quién sospecha el pueblo, sin nombres", game.anonSuspicions) { game.anonSuspicions = it; game.saveConfig() }
                    }
                }

                SectionTitle("¿Cómo se juega la noche?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !game.narrator, onClick = { game.narrator = false; game.saveConfig() },
                        label = { Text("📱 Pasando el celular") }, modifier = Modifier.testTag("night-pass"))
                    FilterChip(selected = game.narrator, onClick = { game.narrator = true; game.saveConfig() },
                        label = { Text("🎙️ Narrador") }, modifier = Modifier.testTag("night-narrator"))
                }
                Muted(
                    if (game.narrator) "El celular queda en la mesa y una voz narra la noche: todos cierran los ojos y solo abre los ojos el rol que llaman."
                    else "Cada uno recibe el celular en su turno y toca un nombre, así nadie sabe quién tiene poder.",
                    Modifier.padding(top = 6.dp),
                )

                SectionTitle("Roles")
                // Primero lo recomendado, para ajustar desde ahí
                if (n >= Rules.MIN_PLAYERS) {
                    val r = game.recommended()
                    val extras = listOfNotNull(if (r.vidente) "Vidente" else null, if (r.doctor) "Doctor" else null, if (r.cazador) "Cazador" else null,
                        if (r.saboteador) "Saboteador" else null)
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp))
                            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text("Recomendado para $n jugadores", fontSize = 13.sp, color = Gold)
                            Text(
                                "${r.lobos} ${if (r.lobos == 1) "lobo" else "lobos"}" + (if (extras.isEmpty()) "" else " · " + extras.joinToString(", ")) +
                                    if (game.isRecommended) "  ✓" else "",
                                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (!game.isRecommended) TextButton(onClick = { game.applyRecommended() }) { Text("Usar", color = Gold) }
                    }
                }
                Stepper("Lobos", game.lobos, canDec = game.lobos > 1, canInc = Rules.setupError(n, game.setup().copy(lobos = game.lobos + 1)) == null,
                    role = Role.LOBO) {
                    game.lobos += it; game.saveConfig()
                }
                Spacer(Modifier.height(3.dp))
                SwitchRow("Vidente", "Descubre si alguien es lobo", game.vidente, role = Role.VIDENTE) { game.vidente = it; game.saveConfig() }
                SwitchRow("Doctor", "Protege a alguien cada noche", game.doctor, role = Role.DOCTOR) { game.doctor = it; game.saveConfig() }
                SwitchRow("Cazador", "Al morir se lleva a alguien", game.cazador, role = Role.CAZADOR) { game.cazador = it; game.saveConfig() }
                SwitchRow("Bufón (opcional)", "Gana solo si el pueblo lo elimina en una votación. Pone caos y risas", game.bufon, tag = "bufon", role = Role.BUFON) {
                    game.bufon = it; game.saveConfig()
                }
                Spacer(Modifier.height(6.dp))
                Muted(
                    "👨‍🌾 Aldeanos: ${maxOf(0, game.aldeanos())}" + (if (game.testigoActive) " · 🕯️ Testigo: 1" else "") +
                        (if (game.story && game.saboteador) " · 🗡️ Saboteador: 1" else "") + (if (game.bufon) " · 🃏 Bufón: 1" else ""),
                    Modifier.padding(start = 4.dp),
                )
                if (game.narrator && game.story && game.witnessEvery > 0 && !game.testigoActive) {
                    Muted("No alcanzan los aldeanos para el Testigo: esta partida será sin testigo.", Modifier.padding(start = 4.dp, top = 2.dp))
                }

                // Más opciones: plegadas para que la configuración no sea tan larga
                val active = listOfNotNull(
                    if (game.revealOnDeath) "revelar rol" else null, if (game.quietFirstNight) "noche tranquila" else null,
                    if (game.accusation) "acusación" else null, if (game.voteLog) "registro de votos" else null,
                    if (game.events) "eventos" else null, if (game.scoring) "puntos" else null,
                    if (!game.narrator) "${game.turnTime(game.story)} s por turno" else null,
                    if (game.bigText) "letra grande" else null, if (!game.sound) "sin sonido" else null,
                )
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { more = !more }.testTag("more-options").padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("⚙️ Más opciones", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (!more) Muted(if (active.isEmpty()) "Todo apagado" else active.joinToString(" · ").replaceFirstChar { it.uppercase() },
                            Modifier.padding(top = 2.dp))
                    }
                    Text(if (more) "▴" else "▾", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (more) {
                    SectionTitle("Partida")
                    SwitchRow("Revelar el rol al morir", "Con narrador, los roles muertos ya no se llaman de noche. Si se apaga, es más difícil", game.revealOnDeath) { game.revealOnDeath = it; game.saveConfig() }
                    SwitchRow("Primera noche tranquila", "La primera noche nadie muere; solo actúa la Vidente", game.quietFirstNight) { game.quietFirstNight = it; game.saveConfig() }
                    SwitchRow("Ronda de acusación", "Antes de votar, todos señalan y los dos más señalados se defienden", game.accusation, tag = "accusation") { game.accusation = it; game.saveConfig() }
                    SwitchRow("Registro de votos", "Después de votar, anotar quién votó por quién", game.voteLog) { game.voteLog = it; game.saveConfig() }
                    SwitchRow("🌙 Eventos de la noche", "Desde la 2ª noche, a veces pasa algo especial: niebla, luna de sangre, tormenta, luna nueva, aullidos, luna clara o una paloma blanca",
                        game.events, tag = "events") { game.events = it; game.saveConfig() }
                    SwitchRow("🏆 Jugar por puntos", "Marcador de la sesión: ganar, sobrevivir y las buenas jugadas suman puntos" +
                        if (game.scoring && !game.voteLog) ". Con registro de votos también se premia votar por un lobo" else "",
                        game.scoring, tag = "scoring") { game.scoring = it; game.saveConfig() }
                    if (game.scoring) {
                        @Suppress("UNUSED_VARIABLE") val r = game.version
                        val (games, _) = game.loadSession()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Muted(if (games == 0) "Sesión nueva" else "Sesión en curso: $games ${if (games == 1) "partida" else "partidas"}", Modifier.weight(1f))
                            if (games > 0) TextButton(onClick = { game.resetSession() }) { Text("Nueva sesión", color = Gold) }
                        }
                    }
                    if (!game.narrator) Column(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text("Tiempo por turno", fontSize = 16.sp)
                        Muted(if (game.story) "Igual para todos. En Historia se tocan dos nombres, así que cada turno dura la mitad más: ${game.turnTime(true)} s" else "Igual para todos de noche")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            listOf(5, 8, 12).forEach { sec ->
                                FilterChip(selected = game.turnSeconds == sec, onClick = { game.turnSeconds = sec; game.saveConfig() },
                                    label = { Text("$sec s") })
                            }
                        }
                    }

                    SectionTitle("Pantalla y sonido")
                    SwitchRow("Letra grande", "Textos más grandes en toda la app", game.bigText, tag = "big-text") { game.bigText = it; game.saveConfig() }
                    SwitchRow("Sonidos", "Viento de noche, mercado de día, aullidos y campanas" + if (game.narrator) ". La voz del narrador suena siempre." else "", game.sound) { game.sound = it; game.saveConfig() }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp)) {
            if (error != null) Muted(error, Modifier.fillMaxWidth().padding(bottom = 8.dp), align = TextAlign.Center)
            BigButton("Repartir roles", enabled = error == null) { game.start() }
        }
    }
}

/** Grupos guardados: un toque cambia toda la lista de jugadores. */
@Composable
fun GroupsHeader(game: Game) {
    var saving by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var replacing by remember { mutableStateOf<NameGroup?>(null) }
    val current = game.currentGroup()
    val canSave = current == null && game.names.size >= 2
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SectionTitle("Jugadores · ${game.names.size}") }
        if (canSave) TextButton(onClick = { saving = true }, modifier = Modifier.testTag("save-group")) { Text("Guardar grupo") }
        if (game.groups.isNotEmpty() || game.known.isNotEmpty()) TextButton(onClick = { editing = true }, modifier = Modifier.testTag("edit-groups")) { Text("Editar") }
    }
    if (game.groups.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            game.groups.forEach { g ->
                FilterChip(
                    selected = g == current, label = { Text("👥 ${g.name} · ${g.players.size}") }, modifier = Modifier.testTag("group-${g.name}"),
                    onClick = { if (g != current) { if (game.unsavedNames(g).isEmpty()) game.loadGroup(g) else replacing = g } },
                )
            }
        }
    }
    if (saving) SaveGroupDialog(game) { saving = false }
    if (editing) EditGroupsDialog(game) { editing = false }
    replacing?.let { g ->
        AlertDialog(
            onDismissRequest = { replacing = null },
            title = { Text("¿Cambiar a ${g.name}?") },
            text = { Text("Estos nombres no están guardados y se quitan de la lista: ${game.unsavedNames(g).joinToString(", ")}.") },
            confirmButton = { TextButton(onClick = { replacing = null; game.loadGroup(g) }) { Text("Cambiar") } },
            dismissButton = { TextButton(onClick = { replacing = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SaveGroupDialog(game: Game, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val old = game.groupNamed(name)
    val save = { if (game.saveGroup(name)) close() }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Guardar grupo") },
        text = {
            Column {
                Text(game.names.joinToString(", "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(20) }, placeholder = { Text("Familia, trabajo…") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group-name"), shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
                if (old != null) Muted("Ya existe \"${old.name}\": se reemplaza por los jugadores de ahora.", Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = save, enabled = name.isNotBlank()) { Text(if (old != null) "Reemplazar" else "Guardar") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } },
    )
}

/** Borrar grupos y nombres guardados (por ejemplo, uno mal escrito). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditGroupsDialog(game: Game, close: () -> Unit) {
    var asking by remember { mutableStateOf<NameGroup?>(null) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Grupos y nombres") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                game.groups.forEach { g ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("👥 ${g.name}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Muted(g.players.joinToString(", "))
                        }
                        TextButton(onClick = { asking = g }, modifier = Modifier.semantics { contentDescription = "Borrar el grupo ${g.name}" }) {
                            Text("✕", color = WolfColor, modifier = Modifier.clearAndSetSemantics { })
                        }
                    }
                }
                if (game.known.isNotEmpty()) {
                    SectionTitle("Nombres que ya jugaron")
                    Muted("Toca uno para olvidarlo. Sus estadísticas no se borran.")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        game.known.toList().forEach { n ->
                            AssistChip(onClick = { game.forgetName(n) }, label = { Text("$n  ✕") },
                                modifier = Modifier.semantics { contentDescription = "Olvidar a $n" })
                        }
                    }
                }
                if (game.groups.isEmpty() && game.known.isEmpty()) Muted("No hay nada guardado.")
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Listo") } },
    )
    asking?.let { g ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("¿Borrar el grupo ${g.name}?") },
            text = { Text("Los jugadores de la lista de ahora no cambian.") },
            confirmButton = { TextButton(onClick = { asking = null; game.deleteGroup(g) }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun Stepper(label: String, value: Int, canDec: Boolean, canInc: Boolean, role: Role? = null, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(start = if (role != null) 10.dp else 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (role != null) {
            RoleArt(role, 40.dp)
            Spacer(Modifier.width(12.dp))
        }
        Text(label, fontSize = 16.sp, modifier = Modifier.weight(1f))
        RoundBtn("−", canDec, "Menos $label".lowercase()) { onChange(-1) }
        Text("$value", fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(40.dp))
        RoundBtn("+", canInc, "Más $label".lowercase()) { onChange(1) }
    }
}

@Composable
fun RoundBtn(t: String, enabled: Boolean, description: String = t, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp)
            .background(if (enabled) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(t, fontSize = 22.sp, color = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline,
            modifier = Modifier.clearAndSetSemantics { })
    }
}

/** Estadísticas por jugador y marcador de la sesión (antes estaban al fondo de la configuración). */
@Composable
fun StatsScreen(game: Game) {
    @Suppress("UNUSED_VARIABLE") val refresh = game.version   // se vuelve a leer tras reiniciar
    var askReset by remember { mutableStateOf(false) }
    val (games, rows) = game.loadSession()
    val stats = game.loadStats()
    Page(bottom = { BigButton("Volver") { game.screen = Screen.Home } }) {
        ScreenTitle("Estadísticas", 30)
        if (rows.isNotEmpty()) {
            SectionTitle("Marcador · $games ${if (games == 1) "partida" else "partidas"}")
            SessionTable(rows)
            TextButton(onClick = { game.resetSession() }) { Text("Empezar sesión nueva", color = Gold) }
        }
        if (stats.isNotEmpty()) {
            SectionTitle("Jugadores")
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Spacer(Modifier.weight(1f))
                Muted("ganadas · como lobo", Modifier.padding(end = 2.dp))
            }
            stats.entries.sortedWith(compareByDescending<Map.Entry<String, PlayerStats>> { it.value.wins }.thenBy { it.key }).forEach { (nm, st) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(nm, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${st.wins}/${st.played}", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Muted("  ·  🐺 ${st.wolfWins}/${st.wolfGames}")
                }
            }
            TextButton(onClick = { askReset = true }) { Text("Reiniciar estadísticas") }
        }
        if (rows.isEmpty() && stats.isEmpty()) Muted("Todavía no hay partidas terminadas.", Modifier.padding(top = 12.dp))
    }
    if (askReset) {
        AlertDialog(
            onDismissRequest = { askReset = false },
            title = { Text("¿Reiniciar estadísticas?") },
            text = { Text("Se borran las ganadas y perdidas de todos los jugadores.") },
            confirmButton = { TextButton(onClick = { askReset = false; game.resetStats() }) { Text("Reiniciar") } },
            dismissButton = { TextButton(onClick = { askReset = false }) { Text("Cancelar") } },
        )
    }
}

// ---------- Repartir ----------

@Composable
fun RevealScreen(game: Game, s: Screen.Reveal) {
    val m = game.match ?: return
    val p = s.index
    var pressed by remember(p) { mutableStateOf(false) }
    var seen by remember(p) { mutableStateOf(false) }
    Page(scroll = false, bottom = {
        BigButton(if (p + 1 < m.size) "Listo, pasar al siguiente" else "Listo, empezar la noche", enabled = seen && !pressed) { game.nextReveal(p) }
    }) {
        Muted("${p + 1} de ${m.size}")
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Muted("Pásale el celular a", align = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(m.names[p], fontSize = 38.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(22.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f).testTag("reveal-box")
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(28.dp))
                .pointerInput(p) {
                    detectTapGestures(onPress = {
                        pressed = true
                        seen = true
                        tryAwaitRelease()
                        pressed = false
                    })
                }
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!pressed) {
                    Text("👆", fontSize = 56.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(if (seen) "Mantén presionado para verlo otra vez" else "Mantén presionado para ver tu rol",
                        fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Muted("Se oculta al soltar. Que nadie más mire 👀", align = TextAlign.Center)
                } else {
                    val r = m.roles[p]
                    RoleArt(r, 132.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Eres ${r.label}", fontSize = 34.sp, fontWeight = FontWeight.Black, color = roleColor(r), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Muted(roleDescription(r), align = TextAlign.Center)
                    if (r == Role.SABOTEADOR) {
                        val pack = m.names.indices.filter { m.isWolf(it) }
                        Spacer(Modifier.height(10.dp))
                        Text("Los lobos son: " + pack.joinToString(", ") { m.names[it] }, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            color = WolfColor, textAlign = TextAlign.Center)
                        Muted("Ellos no saben que estás de su lado.", align = TextAlign.Center)
                    }
                    if (r == Role.LOBO) {
                        val mates = m.wolfMates(p)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (mates.isEmpty()) "No tienes manada: cazas en solitario" else "Tu manada: " + mates.joinToString(", ") { m.names[it] },
                            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WolfColor, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

// ---------- Noche ----------

@Composable
fun NightPassScreen(game: Game, turn: Int) {
    val m = game.match ?: return
    val p = game.order.getOrNull(turn) ?: return
    Page(scroll = false, bottom = { BigButton("Soy ${m.names[p]}") { game.screen = Screen.NightAct(turn) } }) {
        Muted("🌙 Noche ${m.night} · turno ${turn + 1} de ${game.order.size}")
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Muted("Pásale el celular a", align = TextAlign.Center)
            Text(m.names[p], fontSize = 40.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Muted("Inclina el celular para que nadie más vea.", align = TextAlign.Center)
            m.omen?.let { o ->
                Spacer(Modifier.height(20.dp))
                OmenCard(o, if (turn == 0) "Léanlo en voz alta antes de empezar" else null)
            }
        }
    }
}

/** Tarjeta del evento de la noche (es información pública: todos la pueden ver). */
@Composable
fun OmenCard(o: Omen, note: String? = null) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(18.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(o.emoji, fontSize = 40.sp)
        Text(o.title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Gold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(o.text, fontSize = 16.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
        if (note != null) Muted(note, Modifier.padding(top = 6.dp), align = TextAlign.Center)
    }
}

@Composable
fun NightActScreen(game: Game, turn: Int) {
    val m = game.match ?: return
    val p = game.order.getOrNull(turn) ?: return
    val action = m.actionFor(p)
    val targets = remember(turn) { m.targetsFor(p) }
    val proposals = remember(turn) { m.proposalsSoFar() }
    var selected by remember(turn) { mutableIntStateOf(m.chosenTonight(p)) }
    var frame by remember(turn) { mutableIntStateOf(-1) }
    var corrupt by remember(turn) { mutableStateOf(false) }
    val frameTargets = remember(turn) { m.frameTargets(p) }
    val needsFrame = frameTargets.isNotEmpty()
    // En Historia todos tocan un segundo nombre: si solo lo hicieran los lobos, se notaría
    val secondTargets = remember(turn) { if (needsFrame) frameTargets else if (m.options.story) m.aliveList().filter { it != p } else emptyList() }
    val needsSecond = secondTargets.isNotEmpty()
    // Al volver a una partida guardada, quien ya jugó ve lo que escogió y no puede cambiarlo
    var confirmed by remember(turn) { mutableStateOf(m.hasActed(p)) }
    var seer by remember(turn) { mutableStateOf(m.seenTonight(p)) }
    val start = remember(turn) { System.currentTimeMillis() }
    var now by remember(turn) { mutableStateOf(System.currentTimeMillis()) }
    val total = game.turnTime() * 1000L
    LaunchedEffect(turn) {
        while (System.currentTimeMillis() - start < total) { delay(200); now = System.currentTimeMillis() }
        now = System.currentTimeMillis()
    }
    val left = ((total - (now - start)) / 1000.0).let { Math.ceil(it).toInt() }.coerceAtLeast(0)
    val prompt = when (action) {
        Action.ATACAR -> "¿A quién atacan esta noche?"
        Action.PROTEGER -> "¿A quién proteges esta noche?"
        Action.INVESTIGAR -> "¿A quién investigas?"
        Action.SOSPECHAR -> "¿De quién sospechas?"
    }
    Page(bottom = {
        if (!confirmed) {
            BigButton("Confirmar", enabled = selected >= 0 && (!needsSecond || frame >= 0)) {
                seer = game.act(turn, selected, if (needsFrame) frame else -1, corrupt)
                confirmed = true
            }
        } else {
            BigButton(if (left > 0) "Espera $left s…" else "Listo, pasar", enabled = left == 0) { game.endTurn(turn) }
        }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.names[p], fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            QuietRoleChip(m.roles[p])
        }
        Spacer(Modifier.height(14.dp))
        m.omen?.let { o -> if (o == Omen.NIEBLA || o == Omen.SANGRE || o == Omen.LUNA_CLARA || o == Omen.LUNA_NUEVA) Muted("${o.emoji} ${o.title}: ${o.text}", Modifier.padding(bottom = 8.dp)) }
        // Todos ven una tarjeta del mismo tipo arriba (el lobo, su manada; los demás, qué hace su rol),
        // para que desde lejos la pantalla del lobo no se vea distinta. Por lo mismo, nada va en color.
        Column(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (m.roles[p] == Role.LOBO) {
                val mates = m.wolfMates(p).filter { m.alive[it] }
                Text(if (mates.isEmpty()) "No tienes manada: cazas en solitario" else "Tu manada: " + mates.joinToString(", ") { m.names[it] },
                    fontWeight = FontWeight.SemiBold)
                if (m.isQuietNight) Muted(if (m.omen == Omen.LUNA_NUEVA) "Luna nueva: esta noche los lobos no atacan." else "Primera noche tranquila: esta noche los lobos no atacan.")
                proposals.forEach { (w, t) -> Muted("${m.names[w]} propone a ${m.names[t]}") }
            } else {
                Muted(roleDescription(m.roles[p]))
            }
        }
        Spacer(Modifier.height(4.dp))
        if (action == Action.PROTEGER && m.doctorLast >= 0) Muted("No puedes repetir a ${m.names[m.doctorLast]}.")
        Text(prompt, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        if (!confirmed) {
            targets.forEach { t -> PlayerCard(m.names[t], selected == t, "target-${m.names[t]}") { selected = t; if (frame == t) frame = -1 } }
            if (needsSecond) {
                Text(if (needsFrame) "¿A quién incriminan?" else "¿En quién confías?", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))
                Muted(if (needsFrame) "Aparecerá en la escena del crimen junto a uno de ustedes." else "No cambia nada: es para que todos los turnos se vean iguales.")
                Spacer(Modifier.height(6.dp))
                secondTargets.filter { it != selected || (needsFrame && action != Action.ATACAR) }.forEach { t ->
                    PlayerCard(m.names[t], frame == t, "frame-${m.names[t]}") { frame = t }
                }
                if (m.canCorrupt) {
                    SwitchRow("💰 Comprar al próximo testigo", "Solo una vez por partida: verá a dos inocentes", corrupt) { corrupt = it }
                }
            }
        } else {
            // La Vidente lee su respuesta en la misma tarjeta que ven los demás: sin dibujos ni colores que la delaten
            val r = seer
            Box(
                Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp)).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✓", fontSize = 56.sp, color = Moon)
                    Text(
                        when {
                            r != null && r.exact -> "🌕 ${m.names[r.target]} es ${r.role.label}"
                            r != null -> "${m.names[r.target]} ${if (r.isWolf) "ES LOBO" else "no es lobo"}"
                            selected >= 0 -> "Anotado: ${m.names[selected]}"
                            else -> "Anotado"
                        },
                        fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    val wt = game.witnessText(p)
                    if (wt != null) {
                        Spacer(Modifier.height(14.dp))
                        Text("🕯️ Fuiste testigo", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(wt, fontSize = 17.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Muted("Cuando se acabe el tiempo, toca Listo y pasa el celular.", Modifier.fillMaxWidth(), align = TextAlign.Center)
        }
    }
}

// ---------- Amanecer y día ----------

@Composable
fun DawnScreen(game: Game, s: Screen.Dawn) {
    val m = game.match ?: return
    Page(bottom = { BigButton("Continuar") { game.next() } }) {
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(72.dp))   // el sol queda arriba, sin tapar el texto
            Text("Día ${m.night}", fontSize = 36.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(14.dp))
            Text(game.dawnText(s.deaths, s.saved), fontSize = 21.sp, textAlign = TextAlign.Center, lineHeight = 29.sp)
            s.deaths.forEach { d ->
                Spacer(Modifier.height(14.dp))
                if (m.options.revealOnDeath) {
                    Muted("${m.names[d]} era", align = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    RoleChip(m.roles[d])
                } else {
                    Muted("El rol de ${m.names[d]} queda en secreto 🤫", align = TextAlign.Center)
                }
            }
            game.sceneLines()?.let { (head, who) ->
                Spacer(Modifier.height(20.dp))
                SceneCard(head, who)
            }
            game.omenDawnLines().forEach { l ->
                Spacer(Modifier.height(14.dp))
                Text("${m.omen?.emoji ?: ""} $l", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Gold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(18.dp))
            if (m.options.narrator) {
                val fx = LocalFx.current
                val scope = rememberCoroutineScope()
                TextButton(onClick = { val t = game.narration(s); if (t != null) scope.launch { fx?.stopVoice(); fx?.say(t) } }) { Text("🔁 Repetir la narración") }
            } else {
                Muted("Alguien lea esto en voz alta para todos.", align = TextAlign.Center)
            }
        }
    }
}

@Composable
fun HunterScreen(game: Game) {
    val m = game.match ?: return
    val h = m.pendingHunter
    if (h < 0) return
    var pick by remember { mutableIntStateOf(-1) }
    Page(bottom = { BigButton("Disparar", enabled = pick >= 0, color = HunterColor) { game.hunterShoot(pick) } }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            RoleArt(Role.CAZADOR, 110.dp)
            Spacer(Modifier.height(10.dp))
            Text("${m.names[h]} era el Cazador", fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Muted("Antes de morir, se lleva a alguien más. ${m.names[h]}, escoge:", align = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        m.hunterTargets().forEach { t -> PlayerCard(m.names[t], pick == t, "target-${m.names[t]}") { pick = t } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayScreen(game: Game) {
    val m = game.match ?: return
    Page(bottom = {
        if (m.stormDay) {
            BigButton("⛈️ Hoy no se vota: empezar la noche") { game.stormSkip() }
        } else if (game.accusation) {
            BigButton("Empezar la acusación") { game.startAccusation() }
            TextButton(onClick = { game.screen = Screen.Vote }, modifier = Modifier.fillMaxWidth()) { Text("Saltar a la votación") }
        } else {
            BigButton("Ir a votar") { game.screen = Screen.Vote }
        }
    }) {
        ScreenTitle("☀️ Día ${m.night}", 30)
        Muted(if (m.stormDay) "Por la tormenta hoy no hay votación, pero pueden discutir." else "Discutan quién puede ser lobo.")
        Spacer(Modifier.height(10.dp))
        DiscussionTimer(game)
        game.omenDawnLines().forEach { l -> Text("${m.omen?.emoji ?: ""} $l", color = Gold, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
        game.sceneLines()?.let { (head, who) ->
            Spacer(Modifier.height(12.dp))
            SceneCard(head, who)
        }
        if (m.options.story && game.anonSuspicions) {
            val sus = game.morningSuspicions()
            if (sus.isNotEmpty()) {
                SectionTitle("De quién sospecha el pueblo (anónimo)")
                sus.forEach { (n, c) -> Muted("$n · $c", Modifier.padding(vertical = 1.dp)) }
            }
        }
        val yv = game.yesterdayVotes()
        if (yv.isNotEmpty()) {
            SectionTitle("Votos de ayer")
            yv.forEach { Muted(it, Modifier.padding(vertical = 1.dp)) }
        }
        SectionTitle("Vivos · ${m.aliveList().size}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            m.aliveList().forEach { a ->
                Box(Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(99.dp)).padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(m.names[a])
                }
            }
        }
        val dead = m.log.filterIsInstance<Event.Died>()
        if (dead.isNotEmpty()) {
            SectionTitle("Eliminados")
            dead.forEach { d ->
                val role = if (m.options.revealOnDeath) " · ${m.roles[d.player].emoji} ${m.roles[d.player].label}" else ""
                Muted("${m.names[d.player]}$role", Modifier.padding(vertical = 2.dp))
            }
        }
        if (m.options.story) {
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("💡 " + game.tips[m.night % game.tips.size], color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun SceneCard(head: String, who: List<String>) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(18.dp)).padding(16.dp),
    ) {
        Text("🔎 Escena del crimen", fontWeight = FontWeight.Bold, color = Gold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Text(head, fontSize = 17.sp, lineHeight = 23.sp)
        Spacer(Modifier.height(6.dp))
        who.forEach { Text("• $it", fontSize = 17.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        Spacer(Modifier.height(6.dp))
        Muted("Al menos uno de ellos es lobo… y uno fue incriminado.")
    }
}

// ---------- Ronda de acusación ----------

@Composable
fun AccuseScreen(game: Game) {
    val m = game.match ?: return
    var count by remember { mutableIntStateOf(3) }
    val chosen = remember { mutableStateListOf<Int>() }
    val fx = LocalFx.current
    val narr = m.options.narrator && !game.fastNarrator
    LaunchedEffect(Unit) {
        while (count > 0) { if (narr) fx?.sayNow(Voz.count(count)); delay(1000); count-- }
        if (narr) fx?.sayNow(Voz.clip("¡Señalen!", "senalen"))
    }
    Page(bottom = {
        if (count == 0) {
            BigButton(if (chosen.size == 1) "Escuchar defensa" else "Escuchar defensas", enabled = chosen.size in 1..2) { game.accused(chosen.toList()) }
        }
        TextButton(onClick = { game.screen = Screen.Day }, modifier = Modifier.fillMaxWidth()) { Text("Volver al día") }
    }) {
        if (count > 0) {
            Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Muted("Todos señalen a su sospechoso en…", align = TextAlign.Center)
                Text("$count", fontSize = 120.sp, fontWeight = FontWeight.Black, color = Gold)
            }
        } else {
            Text("👉 ¡Señalen!", fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 44.dp))
            Muted("Toquen a los dos más señalados (o a uno si fue clarísimo).")
            Spacer(Modifier.height(12.dp))
            m.aliveList().forEach { a ->
                PlayerCard(m.names[a], a in chosen, "acc-${m.names[a]}") {
                    if (a in chosen) chosen.remove(a) else if (chosen.size < 2) chosen.add(a)
                }
            }
        }
    }
}

@Composable
fun DefenseScreen(game: Game, s: Screen.Defense) {
    val m = game.match ?: return
    val p = s.candidates[s.index]
    val ctx = LocalContext.current
    var left by remember(s.index) { mutableIntStateOf(30) }
    val fx = LocalFx.current
    val narr = m.options.narrator && !game.fastNarrator
    LaunchedEffect(s.index) {
        if (narr) fx?.sayNow(Voz("${m.names[p]}, tienes treinta segundos para defenderte.",
            listOf(Voz.Seg.Name(m.names[p]), Voz.Seg.Clip("defensa"))))
        while (left > 0) { delay(1000); left-- }
        buzz(ctx)
        if (narr) fx?.sayNow(Voz.clip("Se acabó el tiempo.", "tiempo"))
    }
    Page(scroll = false, bottom = {
        BigButton(if (s.index + 1 < s.candidates.size) "Siguiente defensa" else "Ir a la votación") { game.nextDefense(s) }
    }) {
        Muted("Defensa ${s.index + 1} de ${s.candidates.size}")
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🗣️", fontSize = 64.sp)
            Text(m.names[p], fontSize = 40.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Muted("tiene la palabra. Los demás, escuchen.", align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Text("0:%02d".format(left), fontSize = 56.sp, fontWeight = FontWeight.Bold, color = if (left <= 5) WolfColor else Moon)
        }
    }
}

@Composable
fun FinalVoteScreen(game: Game, candidates: List<Int>) {
    val m = game.match ?: return
    var pick by remember { mutableIntStateOf(-1) }
    var askNobody by remember { mutableStateOf(false) }
    Page(bottom = {
        GhostButton(if (candidates.size > 1) "Empate o nadie: no eliminar" else "No eliminar a nadie") { askNobody = true }
        TextButton(onClick = { game.screen = Screen.Day }, modifier = Modifier.fillMaxWidth()) { Text("Volver al día") }
    }) {
        ScreenTitle("¿A quién elimina el pueblo?")
        Muted(
            if (candidates.size > 1) "Voten solo entre los acusados y toquen al más votado."
            else "Levante la mano quien quiera eliminar a ${m.names[candidates[0]]}. Si es la mayoría, toquen su nombre."
        )
        Spacer(Modifier.height(12.dp))
        candidates.filter { m.alive[it] }.forEach { a -> PlayerCard(m.names[a], false, "target-${m.names[a]}") { pick = a } }
    }
    if (pick >= 0) {
        AlertDialog(
            onDismissRequest = { pick = -1 },
            title = { Text("¿Eliminar a ${m.names[pick]}?") },
            confirmButton = { TextButton(onClick = { val x = pick; pick = -1; game.vote(x) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { pick = -1 }) { Text("Cancelar") } },
        )
    }
    if (askNobody) NobodyDialog(onDismiss = { askNobody = false }) { askNobody = false; game.vote(null) }
}

/** Confirmación antes de que el pueblo no elimine a nadie (no se puede deshacer). */
@Composable
fun NobodyDialog(title: String = "¿No eliminar a nadie hoy?", onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text("Nadie sale eliminado y empieza la noche.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Sí, a dormir") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

// ---------- Registro de votos ----------

@Composable
fun VoteLogScreen(game: Game, s: Screen.VoteLog) {
    val m = game.match ?: return
    val votes = remember { mutableStateMapOf<Int, Int>() }
    var editing by remember { mutableIntStateOf(-1) }
    Page(bottom = {
        BigButton("Guardar votos") { game.saveVotes(votes.toMap(), s.eliminated) }
        TextButton(onClick = { game.saveVotes(emptyMap(), s.eliminated) }, modifier = Modifier.fillMaxWidth()) { Text("Omitir") }
    }) {
        ScreenTitle("¿Quién votó por quién?")
        Muted("Mañana se mostrará en el día. Toca a cada uno para anotar su voto.")
        Spacer(Modifier.height(12.dp))
        s.voters.forEach { v ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface).clickable { editing = v }.testTag("voter-${m.names[v]}")
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(m.names[v], fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val t = votes[v]
                Text(if (t == null) "—" else if (t < 0) "nadie" else "→ ${m.names[t]}", color = if (t == null) MaterialTheme.colorScheme.onSurfaceVariant else Moon)
            }
        }
    }
    if (editing >= 0) {
        AlertDialog(
            onDismissRequest = { editing = -1 },
            title = { Text("${m.names[editing]} votó por…") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (s.voters.filter { it != editing } + -1).forEach { t ->
                        Text(
                            if (t < 0) "Nadie" else m.names[t], fontSize = 17.sp,
                            modifier = Modifier.fillMaxWidth().clickable { votes[editing] = t; editing = -1 }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editing = -1 }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscussionTimer(game: Game) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val end = game.timerEnd
    LaunchedEffect(end) {
        while (end > 0) {
            now = System.currentTimeMillis()
            if (now >= end) {
                game.timerEnd = 0L
                buzz(ctx)
                break
            }
            delay(250)
        }
    }
    val left = if (end > 0) ((end - now + 999) / 1000).toInt().coerceAtLeast(0) else 0
    val running = end > 0
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⏱️", fontSize = 22.sp, modifier = Modifier.clearAndSetSemantics { })
            Spacer(Modifier.width(8.dp))
            Text(
                "%d:%02d".format(left / 60, left % 60), fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                color = if (running && left <= 10) WolfColor else if (running) Moon else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (running) TextButton(onClick = { game.timerEnd = 0L }) { Text("Parar") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 120, 180, 300).forEach { secs ->
                FilterChip(selected = false, onClick = { game.timerEnd = System.currentTimeMillis() + secs * 1000L }, label = { Text("${secs / 60} min") })
            }
        }
    }
}

// ---------- Votación ----------

@Composable
fun VoteScreen(game: Game) {
    val m = game.match ?: return
    var pick by remember { mutableIntStateOf(-1) }
    var askNobody by remember { mutableStateOf(false) }
    Page(bottom = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Hubo empate", Modifier.weight(1f)) { game.screen = Screen.TieSelect }
            GhostButton("Nadie", Modifier.weight(1f)) { askNobody = true }
        }
        TextButton(onClick = { game.screen = Screen.Day }, modifier = Modifier.fillMaxWidth()) { Text("Volver al día") }
    }) {
        ScreenTitle("¿A quién elimina el pueblo?")
        Muted("Voten en voz alta o señalando, y toquen al más votado.")
        Spacer(Modifier.height(12.dp))
        m.aliveList().forEach { a -> PlayerCard(m.names[a], false, "target-${m.names[a]}") { pick = a } }
    }
    if (pick >= 0) {
        AlertDialog(
            onDismissRequest = { pick = -1 },
            title = { Text("¿Eliminar a ${m.names[pick]}?") },
            confirmButton = { TextButton(onClick = { val p = pick; pick = -1; game.vote(p) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { pick = -1 }) { Text("Cancelar") } },
        )
    }
    if (askNobody) NobodyDialog(onDismiss = { askNobody = false }) { askNobody = false; game.vote(null) }
}

@Composable
fun TieSelectScreen(game: Game) {
    val m = game.match ?: return
    val chosen = remember { mutableStateListOf<Int>() }
    Page(bottom = {
        BigButton("Votar de nuevo entre ellos", enabled = chosen.size >= 2) { game.screen = Screen.TieVote(chosen.toList().sorted()) }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { game.screen = Screen.Vote }, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }) {
        ScreenTitle("¿Entre quiénes fue el empate?")
        Muted("Toca a los empatados.")
        Spacer(Modifier.height(12.dp))
        m.aliveList().forEach { a ->
            PlayerCard(m.names[a], a in chosen, "tie-${m.names[a]}") { if (a in chosen) chosen.remove(a) else chosen.add(a) }
        }
    }
}

@Composable
fun TieVoteScreen(game: Game, candidates: List<Int>) {
    val m = game.match ?: return
    var pick by remember { mutableIntStateOf(-1) }
    var askTie by remember { mutableStateOf(false) }
    Page(bottom = {
        GhostButton("Empataron otra vez") { askTie = true }
        TextButton(onClick = { game.screen = Screen.TieSelect }, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }) {
        ScreenTitle("Desempate", 28)
        Muted("Voten otra vez solo entre ellos. Si vuelven a empatar, hoy nadie muere.")
        Spacer(Modifier.height(12.dp))
        candidates.forEach { a -> PlayerCard(m.names[a], false, "target-${m.names[a]}") { pick = a } }
    }
    if (pick >= 0) {
        AlertDialog(
            onDismissRequest = { pick = -1 },
            title = { Text("¿Eliminar a ${m.names[pick]}?") },
            confirmButton = { TextButton(onClick = { val p = pick; pick = -1; game.vote(p) }) { Text("Eliminar") } },
            dismissButton = { TextButton(onClick = { pick = -1 }) { Text("Cancelar") } },
        )
    }
    if (askTie) NobodyDialog("¿Empataron otra vez?", onDismiss = { askTie = false }) { askTie = false; game.vote(null) }
}

@Composable
fun EliminatedScreen(game: Game, s: Screen.Eliminated) {
    val m = game.match ?: return
    Page(scroll = false, bottom = { BigButton("Continuar") { game.next() } }) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.player < 0) {
                Text("⚖️", fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text("El pueblo no eliminó a nadie", fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Muted("Todos a dormir… y que tengan cuidado.", align = TextAlign.Center)
            } else {
                if (m.options.revealOnDeath) RoleArt(m.roles[s.player], 120.dp)
                else Text(if (s.cause == Cause.CAZADOR) "🏹" else "⚖️", fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text(m.names[s.player], fontSize = 34.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Muted(if (s.cause == Cause.CAZADOR) "cayó por el disparo del cazador" else "sale del juego por votación", align = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                val jester = s.cause == Cause.VOTO && m.roles[s.player] == Role.BUFON
                if (jester) {
                    Text("🃏 ¡Era el Bufón!", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Gold, textAlign = TextAlign.Center)
                    Muted("Quería salir por votación… y lo logró. Ya ganó, pero la partida sigue.", align = TextAlign.Center)
                } else if (m.options.revealOnDeath) {
                    Muted("Era", align = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    RoleChip(m.roles[s.player])
                } else {
                    Muted("Su rol queda en secreto 🤫", align = TextAlign.Center)
                }
            }
        }
    }
}

// ---------- Final ----------

@Composable
fun EndScreen(game: Game) {
    val m = game.match ?: return
    val w = m.winner ?: return
    Page(bottom = {
        BigButton("Otra partida") { game.startOrSetup() }
        Spacer(Modifier.height(10.dp))
        GhostButton("Cambiar jugadores") { game.screen = Screen.Setup }
    }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            WinnerBadge(w)
            Spacer(Modifier.height(10.dp))
            Text(if (w == Team.LOBOS) "¡Ganan los lobos!" else "¡Gana el pueblo!", fontSize = 32.sp, fontWeight = FontWeight.Black,
                color = if (w == Team.LOBOS) WolfColor else VillageColor, textAlign = TextAlign.Center)
            Muted("Después de ${m.night} ${if (m.night == 1) "noche" else "noches"}", align = TextAlign.Center)
            if (m.bufonWon) Text("🃏 …y el Bufón también ganó", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Gold)
            if (w == Team.LOBOS && m.roles.contains(Role.SABOTEADOR)) Muted("🗡️ El Saboteador gana con ellos", align = TextAlign.Center)
        }
        SectionTitle("Roles")
        // Primero los ganadores
        m.names.indices.sortedBy { if (m.isWinner(it)) 0 else 1 }.forEach { i ->
            val win = m.isWinner(i)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .background(if (win) roleColor(m.roles[i]).copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoleArt(m.roles[i], 40.dp, ring = win)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.names[i] + if (!m.alive[i]) " ✝" else "", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (m.alive[i]) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(m.roles[i].label, color = roleColor(m.roles[i]), fontSize = 14.sp)
                }
                if (win) Text("🏆", fontSize = 20.sp)
            }
        }
        if (game.scoring) ScoreBoard(game, m)
        val sus = game.suspicions()
        if (sus.isNotEmpty()) {
            SectionTitle("Lo que pensaba el pueblo")
            sus.forEach { (n, c) -> Muted("$n · $c ${if (c == 1) "sospecha" else "sospechas"}", Modifier.padding(vertical = 2.dp)) }
        }
        SectionTitle("Así fue la partida")
        game.timeline().forEach { line ->
            Text(line, fontSize = 15.sp, modifier = Modifier.padding(vertical = 3.dp),
                fontWeight = if (line.startsWith("🌙") || line.startsWith("☀️")) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

/** Puntos de la partida y marcador de la sesión (solo si se juega por puntos). */
@Composable
private fun ScoreBoard(game: Game, m: Match) {
    @Suppress("UNUSED_VARIABLE") val r = game.version
    SectionTitle("Puntos de esta partida")
    game.matchScore().sortedByDescending { it.total }.forEach { line ->
        Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(m.names[line.player], fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("+${line.total}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (line.total > 0) Gold else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (line.parts.isNotEmpty()) Muted(line.parts.joinToString(" · ") { "${it.label} +${it.points}" })
        }
    }
    val (games, rows) = game.loadSession()
    if (rows.isNotEmpty()) {
        SectionTitle("Marcador · $games ${if (games == 1) "partida" else "partidas"}")
        SessionTable(rows)
        TextButton(onClick = { game.resetSession() }) { Text("Empezar sesión nueva") }
    }
}

/** Podio y tabla del marcador de la sesión (al final de la partida y en Estadísticas). */
@Composable
fun SessionTable(rows: List<SessionRow>) {
    if (rows.size >= 2) Podium(rows.take(3))
    rows.forEachIndexed { k, row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (k == 0) "👑" else "${k + 1}.", fontSize = 17.sp, modifier = Modifier.width(36.dp))
            Text(row.name, fontSize = 17.sp, fontWeight = if (k == 0) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Muted("${row.wins}🏆 ")
            Text("${row.points} pts", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Gold)
        }
    }
}

// ---------- Modo narrador ----------

@Composable
fun NarratorReadyScreen(game: Game) {
    val fx = LocalFx.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var voiceOk by remember { mutableStateOf(fx?.voiceReady == true) }
    LaunchedEffect(Unit) {
        repeat(20) { if (fx?.voiceReady == true) { voiceOk = true; return@LaunchedEffect }; delay(300) }
    }
    Page(bottom = { BigButton("Empezar la noche") { game.beginNight() } }) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🎙️", fontSize = 64.sp)
            Text("Modo narrador", fontSize = 30.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(14.dp))
        listOf(
            "📱 Pongan el celular en el centro de la mesa, con la pantalla hacia arriba y el volumen alto.",
            "😴 Cuando el narrador lo diga, todos cierran los ojos. Solo abre los ojos el rol que llamen.",
            "👆 Si te llaman, toca tu elección en la pantalla sin hacer ruido y vuelve a cerrar los ojos.",
            "🥁 Mientras sea de noche, todos golpeen suavemente la mesa con los dedos para tapar los toques.",
        ).forEach { Text(it, fontSize = 17.sp, lineHeight = 24.sp, modifier = Modifier.padding(vertical = 6.dp)) }
        Spacer(Modifier.height(8.dp))
        if (!voiceOk) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("Este celular no tiene voz en español", fontWeight = FontWeight.Bold, color = Gold)
                Spacer(Modifier.height(4.dp))
                Text("Instálala en Ajustes → Idioma → Salida de texto a voz (motor de Google, español). Sin voz, alguien tendrá que leer en voz alta lo que aparece en pantalla.",
                    color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 15.sp)
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Abrir ajustes de voz", color = Gold) }
            }
        }
        TextButton(onClick = { scope.launch { fx?.stopVoice(); fx?.say(Voz.clip("Hola. Esta noche yo seré su narrador. Que nadie haga trampa.", "prueba")) } },
            modifier = Modifier.fillMaxWidth()) { Text("🔊 Probar la voz") }
    }
}

private enum class NPhase { TALK, ACT, DONE, WAIT }

/**
 * Un paso del guion de la noche: el narrador llama al rol, espera su elección (o simula el turno si el
 * rol ya murió), le pide cerrar los ojos y sigue con el siguiente.
 */
@Composable
fun NarratorNightScreen(game: Game, step: Int) {
    val m = game.match ?: return
    val st = game.steps.getOrNull(step) ?: return
    val fx = LocalFx.current
    var phase by remember(step) { mutableStateOf(NPhase.TALK) }
    var caption by remember(step) { mutableStateOf(game.callOpen(st.call).text) }
    val done = remember(step) { CompletableDeferred<Unit>() }
    LaunchedEffect(step) {
        val fast = game.fastNarrator
        suspend fun say(v: Voz) {
            caption = v.text
            if (fx != null) fx.say(v, fast) else delay(if (fast) 30L else 700L + v.text.length * 70L)
        }
        when (st.call) {
            Call.INTRO -> { say(game.callOpen(st.call)); delay(if (fast) 30L else 2_500L) }
            Call.AMANECER -> say(game.callOpen(st.call))
            else -> {
                say(game.callOpen(st.call))
                val t0 = System.currentTimeMillis()
                if (st.actor >= 0) {
                    phase = NPhase.ACT
                    done.await()
                    val used = System.currentTimeMillis() - t0
                    val min = game.minHold()
                    phase = NPhase.DONE
                    if (used < min) delay(min - used)
                    game.noteRealDuration(maxOf(used, min))
                } else {
                    phase = NPhase.WAIT
                    delay(game.fakeDuration())
                }
                phase = NPhase.TALK
                say(game.callClose(st.call))
                delay(game.pauseAfterClose())
            }
        }
        game.narratorNext(step)
    }

    if (phase == NPhase.ACT) {
        NarratorAct(game, m, st) { if (!done.isCompleted) done.complete(Unit) }
        return
    }
    Page(scroll = false) {
        Muted("🌙 Noche ${m.night}")
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (phase == NPhase.DONE) {
                Text("✓", fontSize = 64.sp, color = Moon)
                Text("Listo. Cierra los ojos.", fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            } else {
                Text(if (st.call == Call.AMANECER) "🌅" else "🌙", fontSize = 72.sp)
                Spacer(Modifier.height(18.dp))
                Text(caption, fontSize = 22.sp, lineHeight = 30.sp, textAlign = TextAlign.Center, modifier = Modifier.testTag("narrator-caption"))
                Spacer(Modifier.height(18.dp))
                Muted(if (st.call == Call.AMANECER) "Ya pueden abrir los ojos" else "Ojos cerrados… solo abre los ojos el rol que llamen", align = TextAlign.Center)
            }
        }
    }
}

/** Lo que ve el rol llamado mientras los demás tienen los ojos cerrados. */
@Composable
private fun NarratorAct(game: Game, m: Match, st: NarratorStep, onDone: () -> Unit) {
    val actor = st.actor
    val cover = LocalSkyCover.current
    DisposableEffect(cover) { cover.content = true; onDispose { cover.content = false } }
    var selected by remember(st) { mutableIntStateOf(-1) }
    var frame by remember(st) { mutableIntStateOf(-1) }
    var corrupt by remember(st) { mutableStateOf(false) }
    // Al volver a una partida guardada: quien ya escogió no escoge otra vez, y la Vidente ve lo mismo
    val already = remember(st) { if (st.call == Call.LOBOS) game.wolvesDone() else st.call == Call.DOCTOR && m.hasActed(actor) }
    var seer by remember(st) { mutableStateOf(if (st.call == Call.VIDENTE) m.seenTonight(actor) else null) }
    if (already) {
        Page(bottom = { BigButton("Listo") { onDone() } }) {
            RoleHeader(if (st.call == Call.LOBOS) Role.LOBO else Role.DOCTOR, if (st.call == Call.LOBOS) "Lobos" else Role.DOCTOR.label)
            Spacer(Modifier.height(16.dp))
            Text("La elección de esta noche ya quedó guardada.", fontSize = 21.sp, lineHeight = 29.sp)
        }
        return
    }
    when (st.call) {
        Call.LOBOS -> {
            val quiet = m.isQuietNight
            val story = m.options.story
            val targets = remember(st) { if (quiet) emptyList() else m.targetsFor(actor) }
            val frameTargets = remember(st) { m.frameTargets(actor) }
            val needsFrame = story && frameTargets.isNotEmpty()
            val ready = (quiet || selected >= 0) && (!needsFrame || frame >= 0)
            Page(bottom = {
                BigButton(if (quiet && !needsFrame) "Listo" else "Confirmar", enabled = ready, color = WolfColor) {
                    game.narratorWolves(selected, if (needsFrame) frame else -1, corrupt)
                    onDone()
                }
            }) {
                RoleHeader(Role.LOBO, "Lobos")
                val pack = m.names.indices.filter { m.alive[it] && m.isWolf(it) }
                Text("Manada: " + pack.joinToString(", ") { m.names[it] }, color = WolfColor, fontWeight = FontWeight.SemiBold)
                if (quiet) Muted(if (m.omen == Omen.LUNA_NUEVA) "Luna nueva: esta noche no atacan." else "Primera noche tranquila: esta noche no atacan.")
                if (!quiet) {
                    Text("¿A quién atacan?", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    targets.forEach { t -> PlayerCard(m.names[t], selected == t, "target-${m.names[t]}") { selected = t; if (frame == t) frame = -1 } }
                }
                if (needsFrame) {
                    Text("¿A quién incriminan?", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 2.dp))
                    Muted("Aparecerá en la escena del crimen junto a uno de ustedes.")
                    Spacer(Modifier.height(6.dp))
                    frameTargets.filter { it != selected }.forEach { t -> PlayerCard(m.names[t], frame == t, "frame-${m.names[t]}") { frame = t } }
                    if (m.canCorrupt) {
                        SwitchRow("💰 Comprar al próximo testigo", "Solo una vez por partida: verá a dos inocentes", corrupt) { corrupt = it }
                    }
                }
            }
        }
        Call.DOCTOR, Call.VIDENTE -> {
            val targets = remember(st) { m.targetsFor(actor) }
            val isSeer = st.call == Call.VIDENTE
            val r = seer
            Page(bottom = {
                if (r == null) {
                    BigButton("Confirmar", enabled = selected >= 0) {
                        val res = game.narratorAct(actor, selected)
                        if (isSeer && res != null) seer = res else onDone()
                    }
                } else {
                    BigButton("Ya lo vi") { onDone() }
                }
            }) {
                RoleHeader(if (isSeer) Role.VIDENTE else Role.DOCTOR)
                if (r == null) {
                    if (!isSeer && m.doctorLast >= 0) Muted("No puedes repetir a ${m.names[m.doctorLast]}.")
                    Text(if (isSeer) "¿A quién investigas?" else "¿A quién proteges esta noche?", fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 10.dp))
                    targets.forEach { t -> PlayerCard(m.names[t], selected == t, "target-${m.names[t]}") { selected = t } }
                } else {
                    SeerCard(m, r, Modifier.padding(top = 16.dp))
                }
            }
        }
        Call.TESTIGO -> {
            Page(bottom = { BigButton("Ya lo vi") { onDone() } }) {
                RoleHeader(Role.TESTIGO)
                Spacer(Modifier.height(16.dp))
                Text(game.witnessText(actor) ?: "Esta noche no viste nada raro.", fontSize = 21.sp, lineHeight = 29.sp)
            }
        }
        else -> LaunchedEffect(st) { onDone() }
    }
}

// ---------- Final vistoso ----------

/** Medallón grande del equipo ganador, que late suave. */
@Composable
fun WinnerBadge(w: Team) {
    val pulse by rememberInfiniteTransition(label = "win").animateFloat(
        0.94f, 1.04f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse",
    )
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val grow by animateFloatAsState(if (shown) 1f else 0.3f, spring(dampingRatio = 0.45f, stiffness = 120f), label = "grow")
    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        RoleArt(if (w == Team.LOBOS) Role.LOBO else Role.ALDEANO, 150.dp, Modifier.graphicsLayer { scaleX = grow * pulse; scaleY = grow * pulse })
    }
}

/** Podio de la sesión: 2.º, 1.º y 3.º con alturas distintas. */
@Composable
private fun Podium(top: List<SessionRow>) {
    val order = listOfNotNull(top.getOrNull(1)?.let { it to 2 }, top[0] to 1, top.getOrNull(2)?.let { it to 3 })
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
        order.forEach { (row, place) ->
            val h by animateDpAsState(if (shown) (when (place) { 1 -> 110; 2 -> 80; else -> 60 }).dp else 0.dp,
                spring(dampingRatio = 0.6f, stiffness = 90f), label = "podio")
            val c = when (place) { 1 -> Gold; 2 -> Color(0xFFC9CCD8); else -> HunterColor }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (place == 1) "👑" else "", fontSize = 22.sp)
                Text(row.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text("${row.points} pts", color = c, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(h).background(Brush.verticalGradient(listOf(c.copy(alpha = 0.55f), c.copy(alpha = 0.15f))), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    contentAlignment = Alignment.TopCenter,
                ) { Text("$place", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Ink, modifier = Modifier.padding(top = 6.dp)) }
            }
        }
    }
}
