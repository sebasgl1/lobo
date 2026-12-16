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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

    private fun game(): Game {
        val g = Game(ApplicationProvider.getApplicationContext())
        val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")
        val roles = listOf(Role.LOBO, Role.LOBO, Role.VIDENTE, Role.DOCTOR, Role.CAZADOR, Role.ALDEANO, Role.ALDEANO, Role.BUFON)
        g.match = Match(names, roles, Options(events = true), Random(1))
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
}
