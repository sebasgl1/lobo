package io.github.sebasgl1.lobo

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Capturas de pantallas que no existían antes (solo con LOBO_SHOTS=1, como Capturas). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class CapturasNuevas {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun save(name: String) {
        rule.mainClock.advanceTimeBy(2_500)
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val img = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(img)) }
        val dir = File("build/capturas").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun estadisticas() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("lobo", Context.MODE_PRIVATE).edit()
            .putString("stats", """{"Ana":"6,4,2,1","Beto":"6,2,1,1","Caro":"5,3,2,2","Dani":"6,1,1,0","Eli":"4,2,0,0"}""")
            .putString("session", """{"games":3,"players":{"Ana":"21,2,3","Beto":"9,1,3","Caro":"15,2,3","Dani":"4,0,3","Eli":"11,1,3"}}""")
            .commit()
        val g = Game(ctx)
        g.screen = Screen.Stats
        rule.mainClock.autoAdvance = false
        rule.setContent { LoboTheme { App(g, SoundFx(ctx)) } }
        save("16_estadisticas")
    }

    private fun withGroups(): Game {
        val g = Game(ApplicationProvider.getApplicationContext<Context>())
        listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer").forEach { g.addName(it) }
        g.saveGroup("Familia")
        listOf("Gabi", "Hugo").forEach { g.addName(it) }
        g.saveGroup("Trabajo"); g.start()
        listOf("Gabi", "Hugo", "Eli").forEach { g.removeName(it) }
        g.match = null; g.screen = Screen.Setup
        rule.mainClock.autoAdvance = false
        rule.setContent { LoboTheme { App(g, SoundFx(ApplicationProvider.getApplicationContext())) } }
        rule.mainClock.advanceTimeBy(1_000)
        return g
    }

    @Test fun grupos() {
        withGroups(); save("19a_grupos")
        rule.onNodeWithTag("group-Familia").performClick(); save("19b_grupo_cargado")
    }

    /** Las ventanas de diálogo se dibujan aparte de la pantalla. */
    private fun saveDialog(name: String) {
        rule.mainClock.advanceTimeBy(1_000); rule.waitForIdle()
        drawDialog(name)
    }

    private fun drawDialog(name: String) {
        val v = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        val img = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(img)) }
        File("build/capturas/$name.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /**
     * Solo la imagen: en Robolectric, un campo de texto dentro de un diálogo nunca queda quieto (pasa hasta con
     * uno vacío), así que no se puede esperar ni escribir. Guardar de verdad se prueba en FlowTest.
     */
    @Test fun grupoGuardar() {
        withGroups()
        rule.onNodeWithTag("save-group").performClick()
        repeat(30) { rule.mainClock.advanceTimeByFrame(); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        drawDialog("19c_guardar_grupo")
    }

    @Test fun grupoEditar() {
        val g = withGroups()
        rule.onNodeWithTag("edit-groups").performClick(); saveDialog("19d_editar_grupos")
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Borrar el grupo Trabajo")).performClick()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Borrar").performClick()
        rule.mainClock.advanceTimeBy(500)
        org.junit.Assert.assertEquals(listOf("Familia"), g.groups.map { it.name })
    }

    @Test fun gruposLetraGrande() { withGroups().bigText = true; save("19e_grupos_letra_grande") }
}
