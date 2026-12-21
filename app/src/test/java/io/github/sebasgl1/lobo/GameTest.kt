package io.github.sebasgl1.lobo

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guardado de la partida, lista de jugadores y flujo, sin Android: preferencias en memoria. */
class GameTest {
    private class FakePrefs : SharedPreferences, SharedPreferences.Editor {
        val map = HashMap<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(k: String, d: String?) = map[k] as String? ?: d
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(k: String, d: MutableSet<String>?) = map[k] as MutableSet<String>? ?: d
        override fun getInt(k: String, d: Int) = map[k] as Int? ?: d
        override fun getLong(k: String, d: Long) = map[k] as Long? ?: d
        override fun getFloat(k: String, d: Float) = map[k] as Float? ?: d
        override fun getBoolean(k: String, d: Boolean) = map[k] as Boolean? ?: d
        override fun contains(k: String) = k in map
        override fun edit() = this
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun putString(k: String, v: String?) = apply { map[k] = v }
        override fun putStringSet(k: String, v: MutableSet<String>?) = apply { map[k] = v }
        override fun putInt(k: String, v: Int) = apply { map[k] = v }
        override fun putLong(k: String, v: Long) = apply { map[k] = v }
        override fun putFloat(k: String, v: Float) = apply { map[k] = v }
        override fun putBoolean(k: String, v: Boolean) = apply { map[k] = v }
        override fun remove(k: String) = apply { map.remove(k) }
        override fun clear() = apply { map.clear() }
        override fun commit() = true
        override fun apply() {}
    }

    private val eight = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")

    private fun started(prefs: FakePrefs, setUp: Game.() -> Unit = {}): Game {
        val g = Game(prefs)
        eight.forEach { assertTrue(g.addName(it)) }
        g.setUp()
        g.start()
        repeat(eight.size) { g.nextReveal(it) }
        return g
    }

    /** Juega los turnos hasta que le toque a [role]; devuelve el turno. */
    private fun Game.playUntil(role: Role): Int {
        val m = match!!
        val turn = order.indexOfFirst { m.roles[it] == role }
        for (t in 0 until turn) {
            screen = Screen.NightAct(t)
            act(t, m.targetsFor(order[t]).first())
            endTurn(t)
        }
        return turn
    }

    @Test fun laVidenteNoPuedeMirarDosVecesCerrandoLaApp() {
        val prefs = FakePrefs()
        val g = started(prefs)
        val turn = g.playUntil(Role.VIDENTE)
        val p = g.order[turn]
        g.screen = Screen.NightAct(turn)
        val target = g.match!!.targetsFor(p).last()
        val seen = g.act(turn, target)
        assertNotNull(seen)

        val back = Game(prefs)                       // se apagó el celular sin avisar
        val m = back.match!!
        assertEquals(Screen.NightPass(turn), back.screen)
        assertTrue(m.hasActed(p))
        assertEquals(target, m.chosenTonight(p))
        assertEquals(seen, m.seenTonight(p))
        assertTrue(runCatching { m.act(p, m.targetsFor(p).first()) }.isFailure)
        back.endTurn(turn)                           // y la noche sigue normal
        for (t in turn + 1 until back.order.size) { back.act(t, m.targetsFor(back.order[t]).first()); back.endTurn(t) }
        assertTrue(back.screen is Screen.Dawn)
    }

    @Test fun conNarradorLosLobosNoEscogenDosVeces() {
        val prefs = FakePrefs()
        val g = started(prefs) { story = true; narrator = true; quietFirstNight = true; applyRecommended() }
        g.beginNight()
        val step = g.steps.indexOfFirst { it.call == Call.LOBOS }
        g.screen = Screen.NarratorNight(step)
        assertFalse(g.wolvesDone())
        val wolf = g.match!!.packActor()
        val framed = g.match!!.frameTargets(wolf).first()
        g.narratorWolves(-1, framed, false)          // noche tranquila: solo incriminan

        val back = Game(prefs)
        assertEquals(Screen.NarratorNight(step), back.screen)
        assertTrue(back.wolvesDone())
        assertEquals(mapOf(wolf to framed), back.match!!.nightFrames())
        back.narratorNext(step)
        assertFalse("otra noche, otra elección", back.match!!.also { it.resolveDawn(); it.startNight() }.let { back.wolvesDone() })
    }

    @Test fun alIrAlInicioSeBorraLaPartidaGuardada() {
        val prefs = FakePrefs()
        val g = started(prefs)
        assertTrue("se guarda en cada paso", "state" in prefs.map)
        g.screen = Screen.Home
        g.saveState()
        assertNull(Game(prefs).match)
    }

    @Test fun elRepartoPropioSeRespetaAlCambiarJugadores() {
        val g = Game(FakePrefs())
        eight.forEach { g.addName(it) }
        assertTrue("con el recomendado, se sigue ajustando", g.isRecommended)
        g.lobos = 1; g.cazador = false; g.saveConfig()
        g.addName("Iris"); g.removeName("Ana")
        assertEquals(RoleSetup(1, vidente = true, doctor = true, cazador = false), g.setup())
        // Si ya no sirve para los que quedan, vuelve al recomendado
        g.lobos = 3
        eight.drop(1).take(2).forEach { g.removeName(it) }
        assertNull(g.setupError())
        assertTrue(g.isRecommended)
    }

    @Test fun nombresRepetidos() {
        val g = Game(FakePrefs())
        g.addName("Ana")
        assertTrue(g.nameTaken(" ana "))
        assertFalse(g.nameTaken("") || g.nameTaken("Beto"))
        assertFalse(g.addName("ANA"))
        assertEquals(1, g.names.size)
    }

    @Test fun unSoloAcusadoTambienSeDefiende() {
        val g = started(FakePrefs())
        g.accused(listOf(3))
        assertEquals(Screen.Defense(0, listOf(3)), g.screen)
        g.nextDefense(g.screen as Screen.Defense)
        assertEquals(Screen.FinalVote(listOf(3)), g.screen)
    }

    @Test fun enHistoriaLosTurnosDuranLaMitadMas() {
        val g = Game(FakePrefs())
        assertEquals(listOf(8, 12), listOf(g.turnTime(false), g.turnTime(true)))
        g.turnSeconds = 1
        assertEquals(2, g.turnTime(true))
    }

    @Test fun gruposSeGuardanSeCarganYSeBorran() {
        val prefs = FakePrefs()
        val g = Game(prefs)
        eight.forEach { g.addName(it) }
        assertNull(g.currentGroup())
        assertFalse("sin nombre no se guarda", g.saveGroup("  "))
        assertTrue(g.saveGroup(" Familia "))
        assertEquals("Familia", g.currentGroup()?.name)
        g.removeName("Hugo"); g.removeName("Gabi")
        assertTrue(g.saveGroup("Trabajo"))

        val back = Game(prefs)
        assertEquals(listOf("Familia", "Trabajo"), back.groups.map { it.name })
        back.loadGroup(back.groups[0])
        assertEquals(eight, back.names.toList())
        assertTrue("el reparto se ajusta al grupo", back.isRecommended)
        assertEquals(eight, Game(prefs).names.toList())

        // Cambiar el orden se recuerda en el grupo; el mismo nombre reemplaza
        back.moveName(1, 0)
        assertEquals("Beto", Game(prefs).groups[0].players.first())
        back.removeName("Ana"); back.saveGroup("familia")
        assertEquals(2, back.groups.size)
        assertEquals(7, back.groups[0].players.size)
        back.deleteGroup(back.groups[0])
        assertEquals(listOf("Trabajo"), Game(prefs).groups.map { it.name })
        assertEquals("borrar el grupo no toca la lista", 7, back.names.size)
    }

    @Test fun losQueYaJugaronSeSugieren() {
        val prefs = FakePrefs()
        val g = started(prefs)
        assertTrue("ya están todos", g.suggestions("").isEmpty())
        g.removeName("Ana"); g.removeName("Beto")
        assertEquals(listOf("Ana", "Beto"), Game(prefs).suggestions(""))
        assertEquals(listOf("Ana"), g.suggestions("an"))
        g.forgetName("Ana")
        assertEquals(listOf("Beto"), Game(prefs).suggestions(""))
    }

    @Test fun avisaSiAlCargarUnGrupoSePierdenNombres() {
        val g = Game(FakePrefs())
        g.addName("Ana"); g.addName("Beto"); g.saveGroup("Dos")
        g.removeName("Ana"); g.addName("Zoe")
        assertEquals(listOf("Zoe"), g.unsavedNames(g.groups[0]))
        g.removeName("Zoe")
        assertTrue(g.unsavedNames(g.groups[0]).isEmpty())
    }

    @Test fun laPrimeraVezLosNombresSalenDeLasEstadisticas() {
        val prefs = FakePrefs()
        prefs.map["stats"] = """{"Ana":"2,1,0,0","Beto":"9,1,0,0"}"""
        prefs.map["groups"] = "dañado"
        assertEquals(listOf("Beto", "Ana"), Game(prefs).suggestions(""))
    }
}
