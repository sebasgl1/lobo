package io.github.sebasgl1.lobo

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Random

/**
 * Capturas de las pantallas en la JVM, sin emulador (solo con LOBO_SHOTS=1).
 *   set LOBO_SHOTS=1 && gradlew.bat :app:testDebugUnitTest --tests "*Capturas*"
 * Quedan en app/build/capturas (PNG)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class Capturas {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        rule.mainClock.advanceTimeBy(2_500)
        rule.waitForIdle()
        // Dibuja la ventana a mano (captureToImage no funciona bien en Robolectric)
        val v = rule.activity.window.decorView
        val img = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(img)) }
        val dir = File("build/capturas").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun game(options: Options = Options(events = true)): Game {
        val g = Game(ApplicationProvider.getApplicationContext<android.content.Context>())
        val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")
        val roles = listOf(Role.LOBO, Role.LOBO, Role.VIDENTE, Role.DOCTOR, Role.CAZADOR, Role.ALDEANO, Role.ALDEANO, Role.BUFON)
        g.match = Match(names, roles, options, Random(1))
        return g
    }

    private fun show(g: Game, s: Screen) {
        g.screen = s
        rule.mainClock.autoAdvance = false
        rule.setContent { LoboTheme { App(g, SoundFx(ApplicationProvider.getApplicationContext())) } }
    }

    @Test fun inicio() { val g = game(); g.match = null; show(g, Screen.Home); save("1_inicio") }

    @Test fun roles() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            LoboTheme {
                Box(Modifier.fillMaxSize()) {
                    SkyBackground(Sky.NIGHT)
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Role.entries.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                row.forEach { r ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) { RoleArt(r, 100.dp); Text(r.label) }
                                }
                            }
                        }
                        RoleChip(Role.VIDENTE)
                    }
                }
            }
        }
        save("2_roles")
    }

    @Test fun nocheConEvento() {
        val g = game(); val m = g.match!!
        // Segunda noche con un evento
        m.startNight(); m.resolveDawn(); m.vote(null)
        var tries = 0
        do { m.startNight(); if (m.omen == null) { m.resolveDawn(); m.vote(null) } } while (m.omen == null && ++tries < 50)
        g.order = m.nightOrder()
        show(g, Screen.NightPass(0)); save("3_noche_evento")
    }

    @Test fun amanecer() {
        val g = game(); val m = g.match!!
        m.startNight(); m.act(0, 5); m.act(1, 5); val d = m.resolveDawn()
        show(g, Screen.Dawn(d.deaths, d.saved)); save("4_amanecer")
    }

    @Test fun finalPueblo() {
        val g = game(); val m = g.match!!
        m.startNight(); m.resolveDawn(); m.vote(0); m.startNight(); m.resolveDawn(); m.vote(1)
        show(g, Screen.End); save("5_final_pueblo")
    }

    @Test fun finalLobos() {
        val g = game(); val m = g.match!!
        listOf(2, 3, 4).forEach { v -> m.startNight(); m.act(0, v); m.act(1, v); m.resolveDawn(); if (m.winner == null) m.vote(listOf(5, 6, 7).first { m.alive[it] }) }
        show(g, Screen.End); save("6_final_lobos")
    }

    // ---------- Revisión de la interfaz (sirven igual en la versión anterior, para comparar antes y después) ----------

    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()

    private fun clickFirst(prefix: String) {
        rule.onAllNodes(SemanticsMatcher("tag $prefix") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(prefix) == true })
            .onFirst().performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(500)
    }

    /** Pantalla de la noche (pasando el celular) del jugador [p], con un nombre ya tocado. */
    private fun night(p: Int, name: String, confirm: Boolean = false, story: Boolean = false) {
        val g = game(Options(story = story)); val m = g.match!!
        m.startNight(); g.order = m.nightOrder()
        show(g, Screen.NightAct(g.order.indexOf(p)))
        rule.mainClock.advanceTimeBy(500)
        clickFirst("target-")
        if (confirm) rule.onNodeWithText("Confirmar").performClick()
        save(name)
    }

    private fun afterFirstNight(): Game {
        val g = game(); val m = g.match!!
        m.startNight(); m.act(0, 5); m.act(1, 5); m.resolveDawn()
        return g
    }

    @Test fun votar() { show(afterFirstNight(), Screen.Vote); save("7a_votar") }
    @Test fun votarLetraGrande() { val g = afterFirstNight(); g.bigText = true; show(g, Screen.Vote); save("7b_votar_letra_grande") }
    @Test fun dia() { show(afterFirstNight(), Screen.Day); save("8a_dia") }
    @Test fun diaLetraGrande() { val g = afterFirstNight(); g.bigText = true; show(g, Screen.Day); save("8b_dia_letra_grande") }

    @Test fun configuracion() {
        val g = game(); g.match = null
        listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo").forEach { g.addName(it) }
        show(g, Screen.Setup); save("9a_config")
        rule.mainClock.autoAdvance = true   // con el reloj detenido, buscar un nodo desplazándose no termina nunca
        rule.onNodeWithTag("setup-list").performScrollToNode(hasTestTag("bufon")); save("9b_config_roles")
        runCatching {   // la versión anterior no tiene "Más opciones"
            rule.onNodeWithTag("setup-list").performScrollToNode(hasTestTag("more-options"))
            rule.onNodeWithTag("more-options").performClick()
        }
        rule.onNodeWithTag("setup-list").performScrollToNode(hasTestTag("big-text")); save("9c_config_opciones")
    }

    @Test fun configuracionLetraGrande() {
        val g = game(); g.match = null; g.bigText = true
        listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo").forEach { g.addName(it) }
        show(g, Screen.Setup)
        rule.mainClock.autoAdvance = true
        runCatching {
            rule.onNodeWithTag("setup-list").performScrollToNode(hasTestTag("more-options"))
            rule.onNodeWithTag("more-options").performClick()
        }
        rule.onNodeWithTag("setup-list").performScrollToNode(hasTestTag("big-text")); save("9d_config_opciones_letra_grande")
    }

    @Test fun comoJugar() {
        val g = game(); g.match = null
        show(g, Screen.HowTo); save("10a_como_jugar")
        if (has("Roles")) { rule.onNodeWithText("Roles").performClick(); save("10b_como_jugar_roles") }
    }

    @Test fun nocheLobo() = night(0, "11a_noche_lobo")
    @Test fun nocheAldeano() = night(5, "11b_noche_aldeano")
    @Test fun vidente() = night(2, "11c_vidente", confirm = true)

    @Test fun anotado() = night(5, "11d_anotado", confirm = true)
    @Test fun historiaLobo() = night(0, "11e_historia_lobo", story = true)
    @Test fun historiaAldeano() = night(5, "11f_historia_aldeano", story = true)

    @Test fun cazador() {
        val g = game(); val m = g.match!!
        m.startNight(); m.act(0, 4); m.act(1, 4); m.resolveDawn()
        show(g, Screen.Hunter); save("12_cazador")
    }

    @Test fun eliminado() { show(afterFirstNight(), Screen.Eliminated(7, Cause.VOTO)); save("13_eliminado_bufon") }
    @Test fun desempate() { show(afterFirstNight(), Screen.TieVote(listOf(6, 7))); save("14_desempate") }
    @Test fun votacionFinal() { show(afterFirstNight(), Screen.FinalVote(listOf(6, 7))); save("15_votacion_final") }
    @Test fun acusadoUnico() { show(afterFirstNight(), Screen.FinalVote(listOf(6))); save("15b_acusado_unico") }

    @Test fun nombreRepetido() {
        val g = game(); g.match = null
        listOf("Ana", "Beto", "Caro").forEach { g.addName(it) }
        show(g, Screen.Setup)
        rule.onNode(hasSetTextAction()).performTextInput("ana"); save("9e_nombre_repetido")
    }

    /** Turno del narrador para [call], con lo que haya pasado antes en [before]. */
    private fun narratorTurn(call: Call, name: String, before: Game.(Match) -> Unit = {}) {
        ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("lobo", 0).edit().putBoolean("fastNarrator", true).commit()
        val g = game(Options(narrator = true)); val m = g.match!!
        g.beginNight()
        g.before(m)
        show(g, Screen.NarratorNight(g.steps.indexOfFirst { it.call == call })); save(name)
    }

    @Test fun narradorVidente() = narratorTurn(Call.VIDENTE, "17a_narrador_vidente")
    @Test fun narradorVidenteInocente() = narratorTurn(Call.VIDENTE, "17b_narrador_no_es_lobo") { narratorAct(2, 5) }
    @Test fun narradorLobosGuardado() = narratorTurn(Call.LOBOS, "17c_narrador_ya_escogieron") { narratorWolves(5, -1, false) }
}
