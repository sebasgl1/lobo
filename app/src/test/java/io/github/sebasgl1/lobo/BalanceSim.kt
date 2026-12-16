package io.github.sebasgl1.lobo

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs

/**
 * Simulador de balance (no corre en el CI: solo con la variable LOBO_SIM=1).
 * Juega miles de partidas con el motor real ([Match]) y jugadores virtuales con un nivel de habilidad:
 * - pueblo hábil: lee mejor quién miente, la vidente revela a tiempo y el doctor cuida a quien importa;
 * - lobos hábiles: mienten mejor y cazan a los roles con poder.
 * Busca, para cada número de jugadores, los repartos más cercanos al 50/50 con habilidad media,
 * y mide cuánto mueve el resultado la habilidad (si no la mueve, el juego sería pura suerte).
 *
 *   set LOBO_SIM=1 && gradlew.bat :app:testDebugUnitTest --tests "*BalanceSim*"
 * Resultado: app/build/simulaciones.txt
 */
class BalanceSim {
    private val games = (System.getenv("LOBO_SIM_GAMES") ?: "3000").toInt()
    private var bufonWins = 0

    /** Una partida simulada; devuelve true si gana el pueblo. */
    private fun play(n: Int, setup: RoleSetup, story: Boolean, town: Double, wolf: Double, rng: Random, events: Boolean = false): Boolean {
        val names = (1..n).map { "J$it" }
        val opts = Options(story = story, witnessEvery = 2, witnessFrom = 2, sceneSize = Rules.sceneSize(n), witnessInScene = story, events = events)
        val m = Match(names, Rules.assignRoles(names, setup, emptyMap(), rng), opts, rng)
        val checked = mutableSetOf<Int>()          // a quién ya miró la vidente
        val foundWolves = mutableSetOf<Int>()      // lobos que conoce la vidente
        var seerOut = false                         // la vidente ya se reveló
        var witnessOut = -1                         // testigo que habló (los lobos lo buscan)
        val seer = m.holder(Role.VIDENTE)

        /** Qué tan sospechoso le parece cada vivo al pueblo. */
        fun weight(p: Int): Double {
            var w = 1.0
            if (m.isWolf(p)) {
                var mult = 1.0 + 3.0 * town * (1.0 - wolf)
                if (m.roles.indices.any { m.alive[it] && m.roles[it] == Role.SABOTEADOR }) mult *= 0.85
                w *= mult
            }
            if (m.roles[p] == Role.BUFON) w *= 1.5                      // se hace el sospechoso a propósito
            if (seerOut && p in checked && p !in foundWolves) w *= 0.3   // la vidente lo "limpió" (¡aunque sea el Saboteador!)
            if (p == m.dove) w *= 0.1                                    // la paloma lo señaló inocente
            return w
        }
        fun pick(cands: List<Int>, wf: (Int) -> Double): Int {
            val ws = cands.map(wf); var r = rng.nextDouble() * ws.sum()
            for ((i, c) in cands.withIndex()) { r -= ws[i]; if (r <= 0) return c }
            return cands.last()
        }
        fun hunter() { while (m.pendingHunter >= 0) m.hunterShoot(pick(m.hunterTargets().filter { it != m.pendingHunter }.ifEmpty { m.hunterTargets() }, ::weight)) }

        var guard = 0
        while (m.winner == null && guard++ < 4 * n) {
            m.startNight()
            val wolfTargets = m.aliveList().filter { !m.isWolf(it) }
            val powers = wolfTargets.filter { m.roles[it] in listOf(Role.VIDENTE, Role.DOCTOR, Role.CAZADOR) }
            val victim = when {
                seerOut && seer >= 0 && m.alive[seer] && rng.nextDouble() < 0.9 -> seer
                witnessOut >= 0 && m.alive[witnessOut] && rng.nextDouble() < 0.7 -> witnessOut
                powers.isNotEmpty() && rng.nextDouble() < 0.5 * wolf -> powers[rng.nextInt(powers.size)]
                else -> wolfTargets[rng.nextInt(wolfTargets.size)]   // al Saboteador no lo conocen: también lo pueden atacar
            }
            val frameT = m.aliveList().filter { !m.isWolf(it) && it != victim }
            for (p in m.nightOrder()) {
                val t = m.targetsFor(p); if (t.isEmpty()) continue
                val choice = when (m.roles[p]) {
                    Role.LOBO -> if (victim in t) victim else t[rng.nextInt(t.size)]
                    Role.DOCTOR -> when {
                        seerOut && seer in t && rng.nextDouble() < 0.6 + 0.3 * town -> seer
                        seer in t && rng.nextDouble() < 0.4 * town -> seer
                        else -> t[rng.nextInt(t.size)]
                    }
                    Role.VIDENTE -> t.filter { it !in checked }.ifEmpty { t }.let { it[rng.nextInt(it.size)] }
                    else -> t[rng.nextInt(t.size)]
                }
                val res = m.act(p, choice)
                if (res != null) { checked.add(res.target); if (res.isWolf) foundWolves.add(res.target) }
                if (m.isWolf(p) && frameT.isNotEmpty()) m.frameTargets(p).filter { it in frameT }.let { if (it.isNotEmpty()) m.frame(p, it[rng.nextInt(it.size)]) }
            }
            val pair = m.witnessPair; val witness = m.witness
            val dawn = m.resolveDawn()
            hunter()
            if (m.winner != null) break

            // ---- Día ----
            if (m.stormDay) { m.vote(null); continue }                   // tormenta: no se vota
            val alive = m.aliveList()
            val knownWolf = foundWolves.firstOrNull { m.alive[it] }
            var target: Int? = null
            if (seer >= 0 && m.alive[seer] && knownWolf != null && (seerOut || rng.nextDouble() < 0.3 + 0.6 * town)) {
                seerOut = true
                if (rng.nextDouble() < 0.95 - 0.4 * wolf) target = knownWolf     // los lobos pueden desmentirla
            }
            if (target == null && story && dawn.scene.isNotEmpty()) {
                val scene = dawn.scene.filter { m.alive[it] }
                val p = pair?.toList()?.filter { m.alive[it] }
                val clue = if (witness >= 0 && m.alive[witness] && p != null) p.filter { it in scene } else emptyList()
                target = when {
                    clue.size == 1 && rng.nextDouble() < 0.3 + 0.5 * town -> { witnessOut = witness; clue[0] }
                    clue.size == 2 && rng.nextDouble() < 0.3 + 0.5 * town -> { witnessOut = witness; pick(clue, ::weight) }
                    rng.nextDouble() < 0.5 + 0.4 * town -> pick(scene, ::weight)
                    else -> null
                }
            }
            if (target == null) target = if (rng.nextDouble() < 0.05) null else pick(alive, ::weight)
            m.vote(target)
            hunter()
        }
        if (m.bufonWon) bufonWins++
        return m.winner == Team.PUEBLO
    }

    private fun rate(n: Int, s: RoleSetup, story: Boolean, town: Double, wolf: Double, seed: Long, g: Int = games, events: Boolean = false): Double {
        val rng = Random(seed)
        var w = 0
        repeat(g) { if (play(n, s, story, town, wolf, rng, events)) w++ }
        return 100.0 * w / g
    }

    private fun label(s: RoleSetup) = buildString {
        append("${s.lobos} lobo${if (s.lobos > 1) "s" else ""}")
        if (s.vidente) append(" +Vid"); if (s.doctor) append(" +Doc"); if (s.cazador) append(" +Caz")
        if (s.saboteador) append(" +Sab"); if (s.bufon) append(" +Buf")
    }

    @Test fun simular() {
        assumeTrue("Solo con LOBO_SIM=1", System.getenv("LOBO_SIM") != null)
        val out = StringBuilder()
        out.appendLine("Simulación de balance · $games partidas por reparto · % de victorias del PUEBLO")
        out.appendLine("Habilidad media = pueblo 0.5 vs lobos 0.5. 'Pueblo hábil' = 0.8 vs 0.2, 'Lobos hábiles' = 0.2 vs 0.8.")
        out.appendLine("Margen de error de cada número: ±${"%.1f".format(100 * 1.96 * Math.sqrt(0.25 / games))} puntos.\n")
        for (story in listOf(false, true)) {
            out.appendLine(if (story) "===== MODO HISTORIA =====" else "===== MODO CLÁSICO =====")
            out.appendLine("n  | recomendado hoy                | medio | pueblo hábil | lobos hábiles || más cerca de 50/50")
            for (n in 5..16) {
                val rec = if (story) Rules.recommendedStory(n) else Rules.recommended(n)
                val seed = n * 1000L + if (story) 1 else 0
                val recMid = rate(n, rec, story, 0.5, 0.5, seed)
                val recHi = rate(n, rec, story, 0.8, 0.2, seed + 1)
                val recLo = rate(n, rec, story, 0.2, 0.8, seed + 2)
                // Todas las combinaciones válidas (siempre con Vidente, que es la base del juego)
                val cands = mutableListOf<RoleSetup>()
                for (l in 1..5) for (doc in listOf(false, true)) for (caz in listOf(false, true))
                    for (sab in if (story) listOf(false, true) else listOf(false)) {
                        val s = RoleSetup(l, vidente = true, doctor = doc, cazador = caz, saboteador = sab)
                        if (Rules.setupError(n, s) == null) cands.add(s)
                    }
                val ranked = cands.map { it to rate(n, it, story, 0.5, 0.5, seed + 7, games / 2) }.sortedBy { abs(it.second - 50) }.take(3)
                val best = ranked.joinToString("  |  ") { (s, r) -> "${label(s)} ${"%.0f".format(r)}%" }
                out.appendLine("%-2d | %-30s | %4.0f%% | %8.0f%%    | %8.0f%%     || %s".format(n, label(rec), recMid, recHi, recLo, best))
            }
            out.appendLine()
        }
        // El Bufón: cuánto le quita al pueblo y cuántas veces gana
        out.appendLine("===== BUFÓN (Clásico, reparto recomendado + Bufón) =====")
        for (n in listOf(6, 8, 10, 12)) {
            val rec = Rules.recommended(n)
            val a = rate(n, rec, false, 0.5, 0.5, 99L + n)
            bufonWins = 0
            val b = rate(n, rec.copy(bufon = true), false, 0.5, 0.5, 99L + n)
            out.appendLine("n=$n: pueblo sin Bufón ${"%.0f".format(a)}% · con Bufón ${"%.0f".format(b)}% · el Bufón gana ${"%.0f".format(100.0 * bufonWins / games)}%")
        }
        // Eventos de la noche: deberían mover poco el balance (unos ayudan a los lobos y otros al pueblo)
        out.appendLine()
        out.appendLine("===== EVENTOS DE LA NOCHE (reparto recomendado, habilidad media) =====")
        for (story in listOf(false, true)) for (n in listOf(6, 8, 10, 12, 14)) {
            val rec = if (story) Rules.recommendedStory(n) else Rules.recommended(n)
            val a = rate(n, rec, story, 0.5, 0.5, 555L + n)
            val b = rate(n, rec, story, 0.5, 0.5, 555L + n, events = true)
            out.appendLine("${if (story) "Historia" else "Clásico "} n=$n: pueblo sin eventos ${"%.0f".format(a)}% · con eventos ${"%.0f".format(b)}% (${"%+.0f".format(b - a)})")
        }
        File("build").mkdirs()
        File("build/simulaciones.txt").writeText(out.toString())
        println(out)
    }
}
