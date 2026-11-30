package io.github.sebasgl1.lobo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Voz grabada: nombres de archivo y que cada audio de la app corresponda a algo del guion. */
class VozTest {
    @Test
    fun slugComoElGuion() {
        assertEquals("n_patino", VozIds.name("Patiño"))
        assertEquals("n_juan_pablo", VozIds.name("Juan Pablo"))
        assertEquals("n_sebastian", VozIds.name(" Sebastián "))
        assertEquals("n_angie", VozIds.name("ANGIE"))
        assertEquals("era_bufon", VozIds.role(Role.BUFON))
    }

    @Test
    fun audiosConocidos() {
        val dir = listOf(File("src/main/assets/voz"), File("app/src/main/assets/voz")).firstOrNull { it.isDirectory } ?: return
        val raros = dir.list()!!.map { it.removeSuffix(".ogg") }.filter { it !in VozIds.PHRASES && !it.startsWith("n_") }
        assertTrue("audios que no son del guion: $raros", raros.isEmpty())
    }

    @Test
    fun cuentaRegresiva() {
        assertEquals("tres", (Voz.count(3).segs.single() as Voz.Seg.Clip).id)
        assertTrue(Voz.count(5).segs.isEmpty())
    }
}
