package io.github.sebasgl1.lobo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** El ícono de la app como lo dibuja Android: círculo, cuadrado redondeado y de un solo color. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class CapturasIcono {
    @Test fun icono() {
        val ic = ApplicationProvider.getApplicationContext<Context>().getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val img = Bitmap.createBitmap(1640, 440, Bitmap.Config.ARGB_8888)
        val c = Canvas(img); c.drawColor(Color.rgb(52, 66, 84))
        /** Android muestra 72 de los 108 dp de cada capa. */
        fun draw(x: Float, y: Float, s: Float, round: Float, layers: List<Drawable>, bg: Int? = null) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(x, y, x + s, y + s, s * round, s * round, Path.Direction.CW) })
            bg?.let { c.drawColor(it) }
            val m = (s / 4).toInt()
            layers.forEach { it.setBounds(x.toInt() - m, y.toInt() - m, (x + s).toInt() + m, (y + s).toInt() + m); it.draw(c) }
            c.restore()
        }
        val full = listOf(ic.background, ic.foreground)
        draw(20f, 20f, 400f, 0.5f, full)
        draw(440f, 20f, 400f, 0.24f, full)
        draw(860f, 20f, 400f, 0.5f, listOf(ic.monochrome!!.mutate().apply { setTint(Color.rgb(20, 50, 90)) }), Color.rgb(190, 215, 250))
        draw(1300f, 20f, 144f, 0.5f, full); draw(1300f, 200f, 72f, 0.5f, full); draw(1300f, 300f, 48f, 0.24f, full)
        File("build/capturas").mkdirs()
        File("build/capturas/18_icono.png").outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
