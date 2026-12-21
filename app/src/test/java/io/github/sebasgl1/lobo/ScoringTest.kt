package io.github.sebasgl1.lobo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Marcador por puntos: victoria por equipo, Bufón, sobrevivir y bonos por jugada. */
class ScoringTest {
    private fun totals(m: Match) = Scoring.score(m).map { it.total }

    @Test fun ganaElPuebloConBonos() {
        val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")
        // 0,1 lobos · 2 vidente · 3 doctor · 4 cazador · 5 bufón · 6,7 aldeanos
        val roles = listOf(Role.LOBO, Role.LOBO, Role.VIDENTE, Role.DOCTOR, Role.CAZADOR, Role.BUFON, Role.ALDEANO, Role.ALDEANO)
        val m = Match(names, roles, Options(), Random(1))

        m.startNight()
        m.act(0, 6); m.act(1, 6); m.act(3, 6)   // atacan a Gabi y el doctor la salva
        m.act(2, 0)                             // la vidente descubre a Ana
        m.resolveDawn()
        m.vote(5); m.recordVote(6, 5)           // el pueblo elimina al Bufón: gana él

        m.startNight()
        m.act(0, 7); m.act(1, 7); m.act(3, 2)   // muere Hugo
        m.resolveDawn()
        m.vote(0); m.recordVote(2, 0); m.recordVote(1, 0)   // eliminan a Ana (lobo); el voto del otro lobo no cuenta

        m.startNight()
        m.act(1, 4); m.act(3, 3)                // muere el cazador…
        m.resolveDawn()
        m.hunterShoot(1)                        // …y su flecha mata al último lobo
        assertEquals(Team.PUEBLO, m.winner)

        //            Ana Beto Caro Dani Eli Fer Gabi Hugo
        assertEquals(listOf(0, 0, 5, 4, 4, 5, 3, 2), totals(m))
    }

    @Test fun gananLosLobosYCobranLosInocentesEliminados() {
        val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli")
        val roles = listOf(Role.LOBO, Role.SABOTEADOR, Role.VIDENTE, Role.ALDEANO, Role.ALDEANO)
        val m = Match(names, roles, Options(), Random(1))
        m.startNight(); m.act(0, 3); m.resolveDawn()
        m.vote(2)                               // el pueblo elimina a su vidente
        m.startNight(); m.act(0, 4); m.resolveDawn()
        assertEquals(Team.LOBOS, m.winner)
        // Lobo y Saboteador: +4 ganar, +1 vivos, +1 por el inocente eliminado
        assertEquals(listOf(6, 6, 0, 0, 0), totals(m))
        assertTrue(Scoring.score(m)[0].parts.any { it.label.startsWith("🎭") })
    }

    /** Mirar varias noches al mismo lobo da un solo punto: descubrirlo cuenta una vez. */
    @Test fun laVidenteCobraCadaLoboUnaSolaVez() {
        val names = listOf("Ana", "Beto", "Caro", "Dani", "Eli", "Fer", "Gabi", "Hugo")
        val roles = listOf(Role.LOBO, Role.LOBO, Role.VIDENTE) + List(5) { Role.ALDEANO }
        val m = Match(names, roles, Options(), Random(1))
        listOf(0, 0, 1).forEach { t -> m.startNight(); m.act(2, t); m.resolveDawn(); m.vote(null) }
        assertEquals(2, Scoring.score(m)[2].total)
    }

    /** En miles de partidas al azar nadie tiene puntos negativos y los ganadores siempre suman. */
    @Test fun milesDePartidasConPuntos() {
        val rng = Random(5)
        repeat(2_000) {
            val n = 5 + rng.nextInt(10)
            val nm = (1..n).map { "J$it" }
            val setup = Rules.recommended(n).copy(bufon = rng.nextBoolean())
            val m = Match(nm, Rules.assignRoles(nm, setup, emptyMap(), rng), Options(), rng)
            while (m.winner == null) {
                m.startNight()
                for (p in m.nightOrder()) m.targetsFor(p).let { if (it.isNotEmpty()) m.act(p, it[rng.nextInt(it.size)]) }
                m.resolveDawn()
                while (m.pendingHunter >= 0) m.hunterShoot(m.hunterTargets().let { it[rng.nextInt(it.size)] })
                if (m.winner != null) break
                val alive = m.aliveList()
                val t = alive[rng.nextInt(alive.size)]
                m.vote(t)
                alive.filter { it != t }.forEach { m.recordVote(it, if (rng.nextBoolean()) t else alive[rng.nextInt(alive.size)]) }
                while (m.pendingHunter >= 0) m.hunterShoot(m.hunterTargets().let { it[rng.nextInt(it.size)] })
            }
            val s = Scoring.score(m)
            s.forEach { line -> line.parts.forEach { assertTrue(it.points > 0) } }
            m.names.indices.filter { m.isWinner(it) }.forEach { assertTrue(s[it].total > 0) }
        }
    }
}
