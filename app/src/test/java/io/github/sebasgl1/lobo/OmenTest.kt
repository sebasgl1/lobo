package io.github.sebasgl1.lobo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Eventos de la noche: cuándo salen y qué cambian. */
class OmenTest {
    private val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")
    // 0,1 lobos · 2 vidente · 3 doctor · 4..7 aldeanos
    private val roles = listOf(Role.LOBO, Role.LOBO, Role.VIDENTE, Role.DOCTOR, Role.ALDEANO, Role.ALDEANO, Role.ALDEANO, Role.ALDEANO)

    /** Una partida en la noche 2 con el evento pedido (busca una semilla que lo dé). */
    private fun nightWith(o: Omen, narrator: Boolean = false): Match {
        for (seed in 0L until 20_000L) {
            val m = Match(names, roles, Options(events = true, narrator = narrator), Random(seed))
            m.startNight(); m.resolveDawn(); m.vote(null)
            m.startNight()
            if (m.omen == o) return m
        }
        error("No salió $o")
    }

    @Test fun sinEventosSiEstanApagados() {
        repeat(200) { seed ->
            val m = Match(names, roles, Options(), Random(seed.toLong()))
            repeat(4) { m.startNight(); assertNull(m.omen); m.resolveDawn(); m.vote(null) }
        }
    }

    @Test fun nuncaLaPrimeraNocheNiDosVecesSeguidas() {
        var withOmen = 0; var nights = 0
        val seeds = Random(7)   // semillas seguidas de java.util.Random dan primeros números parecidos
        repeat(2_000) {
            val m = Match(names, roles, Options(events = true), Random(seeds.nextLong()))
            var last: Omen? = null
            repeat(5) {
                m.startNight()
                if (m.night == 1) assertNull(m.omen) else {
                    nights++
                    m.omen?.let { withOmen++; assertNotEquals("repetido", last, it) }
                }
                last = m.omen
                m.resolveDawn(); m.vote(null)
            }
        }
        val rate = withOmen.toDouble() / nights
        assertTrue("frecuencia $rate", rate in 0.31..0.39)
    }

    @Test fun nieblaLaVidenteNoVe() {
        val m = nightWith(Omen.NIEBLA)
        assertEquals(Action.SOSPECHAR, m.actionFor(2))
        assertNull(m.act(2, 0))
        assertFalse(Call.VIDENTE in nightWith(Omen.NIEBLA, narrator = true).narratorSteps().map { it.call })
    }

    @Test fun lunaDeSangreElDoctorNoProtege() {
        val m = nightWith(Omen.SANGRE)
        assertEquals(Action.SOSPECHAR, m.actionFor(3))
        m.act(0, 4); m.act(1, 4); m.act(3, 4)
        val d = m.resolveDawn()
        assertEquals(listOf(4), d.deaths)
        assertFalse(Call.DOCTOR in nightWith(Omen.SANGRE, narrator = true).narratorSteps().map { it.call })
    }

    @Test fun lunaNuevaLosLobosNoAtacan() {
        val m = nightWith(Omen.LUNA_NUEVA)
        assertTrue(m.isQuietNight)
        assertEquals(Action.SOSPECHAR, m.actionFor(0))
        assertTrue(m.resolveDawn().deaths.isEmpty())
    }

    @Test fun lunaClaraLaVidenteVeElRolExacto() {
        val m = nightWith(Omen.LUNA_CLARA)
        val r = m.act(2, 3)!!
        assertTrue(r.exact)
        assertEquals(Role.DOCTOR, r.role)
    }

    @Test fun tormentaNoSeVota() {
        val m = nightWith(Omen.TORMENTA)
        m.resolveDawn()
        assertTrue(m.stormDay)
        m.vote(null); m.startNight()
        assertFalse(m.stormDay)                      // nunca dos noches seguidas el mismo evento
    }

    @Test fun palomaSenalaAUnInocenteVivo() {
        repeat(50) {
            val m = nightWith(Omen.PALOMA)
            m.act(0, 5); m.act(1, 5)
            m.resolveDawn()
            val d = m.dove
            assertTrue(d >= 0)
            assertTrue(m.alive[d])
            assertEquals(Team.PUEBLO, m.roles[d].team)
        }
    }

    @Test fun conRolReveladoNoHayNieblaSiLaVidenteMurio() {
        repeat(3_000) { seed ->
            val m = Match(names, roles, Options(events = true, revealOnDeath = true), Random(seed.toLong()))
            m.startNight(); m.act(0, 2); m.act(1, 2); m.resolveDawn(); m.vote(null)   // muere la vidente
            m.startNight()
            assertTrue(m.omen != Omen.NIEBLA && m.omen != Omen.LUNA_CLARA)
        }
    }
}
