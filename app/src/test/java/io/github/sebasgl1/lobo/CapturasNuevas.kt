package io.github.sebasgl1.lobo

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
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
}
