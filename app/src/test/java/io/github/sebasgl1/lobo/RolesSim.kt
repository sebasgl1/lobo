package io.github.sebasgl1.lobo

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs

/**
 * Simulador de ROLES NUEVOS (Bruja, Cupido, Alcalde, Lobo Alfa) — solo análisis, no están en la app.
 * Como el motor real no los tiene, este es un modelo aparte del modo Clásico con las mismas
 * heurísticas de [BalanceSim] (votos según sospecha, vidente que se revela, doctor que la cuida…),
 * para comparar "sin el rol" contra "con el rol" en las mismas condiciones.
 *
 *   set LOBO_SIM=1 && gradlew.bat :app:testDebugUnitTest --tests "*RolesSim*"
 * Resultado: app/build/roles.txt
 */
class RolesSim {
    private val games = (System.getenv("LOBO_SIM_GAMES") ?: "3000").toInt()

    data class Cfg(
        val lobos: Int, val doc: Boolean, val caz: Boolean,
        val bruja: Boolean = false, val cupido: Boolean = false, val alcalde: Boolean = false, val alfa: Boolean = false,
    ) {
        val specials get() = 1 + listOf(doc, caz, bruja, cupido).count { it }   // la Vidente siempre
        fun valid(n: Int) = lobos >= 1 && lobos < n - lobos && lobos + specials <= n
        fun label() = buildString {
            append("$lobos lobo${if (lobos > 1) "s" else ""} +Vid")
            if (doc) append(" +Doc"); if (caz) append(" +Caz"); if (bruja) append(" +Bruja")
            if (cupido) append(" +Cupido"); if (alcalde) append(" +Alcalde"); if (alfa) append(" (1 Alfa)")
        }
    }

    enum class R { ALDEANO, LOBO, VIDENTE, DOCTOR, CAZADOR, BRUJA, CUPIDO }

    /** Resultado: 0 pueblo, 1 lobos, 2 enamorados (pareja mixta que queda sola). */
    private fun play(n: Int, c: Cfg, town: Double, wolf: Double, rng: Random): Int {
        val roles = MutableList(n) { R.ALDEANO }
        val deck = buildList {
            repeat(c.lobos) { add(R.LOBO) }; add(R.VIDENTE)
            if (c.doc) add(R.DOCTOR); if (c.caz) add(R.CAZADOR); if (c.bruja) add(R.BRUJA); if (c.cupido) add(R.CUPIDO)
        }
        val seats = (0 until n).shuffled(rng)
        deck.forEachIndexed { i, r -> roles[seats[i]] = r }
        val wolves = roles.indices.filter { roles[it] == R.LOBO }.toMutableSet()
        val alive = BooleanArray(n) { true }
        val alpha = if (c.alfa) wolves.first() else -1
        var alphaUsed = false
        var heal = c.bruja; var poison = c.bruja
        var lovers: Pair<Int, Int>? = null
        var mayor = -1
        var docLast = -1; var docSelf = false
        val checked = mutableSetOf<Int>(); val found = mutableSetOf<Int>()
        var seerOut = false
        fun holder(r: R) = roles.indexOf(r)
        val seer = holder(R.VIDENTE)
        fun aliveList() = (0 until n).filter { alive[it] }
        fun isWolf(p: Int) = p in wolves
        fun mixed() = lovers?.let { (a, b) -> isWolf(a) != isWolf(b) } ?: false

        fun weight(p: Int): Double {
            var w = 1.0
            if (isWolf(p)) w *= 1.0 + 3.0 * town * (1.0 - wolf)
            if (seerOut && p in checked && p !in found) w *= 0.3
            return w
        }
        fun pick(cands: List<Int>, wf: (Int) -> Double): Int {
            val ws = cands.map(wf); var r = rng.nextDouble() * ws.sum()
            for ((i, x) in cands.withIndex()) { r -= ws[i]; if (r <= 0) return x }
            return cands.last()
        }
        fun winner(): Int? {
            val a = aliveList()
            val w = a.count { isWolf(it) }
            val l = lovers
            if (l != null && mixed() && a.size == 2 && alive[l.first] && alive[l.second]) return 2
            if (w == 0) return 0
            if (w >= a.size - w) return 1
            return null
        }
        // Muerte con cascada: enamorado que muere de pena, cazador que dispara, alcalde que pasa el cargo
        fun kill(p: Int) {
            if (!alive[p]) return
            alive[p] = false
            if (p == mayor) {
                val rest = aliveList()
                mayor = if (rest.isEmpty()) -1 else if (isWolf(p)) rest.filter { isWolf(it) }.ifEmpty { rest }.let { it[rng.nextInt(it.size)] }
                    else pick(rest) { 1.0 / weight(it) }
            }
            lovers?.let { (a, b) -> if (p == a) kill(b) else if (p == b) kill(a) }
            if (roles[p] == R.CAZADOR && !isWolf(p)) {
                val t = aliveList(); if (t.isNotEmpty()) kill(pick(t, ::weight))
            }
        }

        var night = 0
        while (winner() == null && night < 4 * n) {
            night++
            // ---- Noche ----
            if (night == 1 && c.cupido && alive[holder(R.CUPIDO)]) {
                val two = aliveList().shuffled(rng).take(2); lovers = two[0] to two[1]
            }
            val loverOfWolf = lovers?.let { (a, b) -> if (mixed()) (if (isWolf(a)) b else a) else -1 } ?: -1
            val prey = aliveList().filter { !isWolf(it) && it != loverOfWolf }
            val powers = prey.filter { roles[it] in listOf(R.VIDENTE, R.DOCTOR, R.CAZADOR, R.BRUJA) }
            val victim = when {
                prey.isEmpty() -> -1
                seerOut && alive[seer] && seer in prey && rng.nextDouble() < 0.9 -> seer
                mayor >= 0 && mayor in prey && rng.nextDouble() < 0.3 -> mayor
                powers.isNotEmpty() && rng.nextDouble() < 0.5 * wolf -> powers[rng.nextInt(powers.size)]
                else -> prey[rng.nextInt(prey.size)]
            }
            // Lobo Alfa: una vez por partida convierte a la víctima en lobo en vez de matarla
            val infect = victim >= 0 && alpha >= 0 && alive[alpha] && !alphaUsed && night >= 2 && rng.nextDouble() < 0.5 + 0.3 * wolf
            // Doctor
            val doc = holder(R.DOCTOR)
            var prot = -1
            if (doc >= 0 && alive[doc]) {
                val t = aliveList().filter { it != docLast && (it != doc || !docSelf) }
                prot = when {
                    seerOut && seer in t && rng.nextDouble() < 0.6 + 0.3 * town -> seer
                    seer in t && rng.nextDouble() < 0.4 * town -> seer
                    t.isEmpty() -> -1
                    else -> t[rng.nextInt(t.size)]
                }
                if (prot == doc) docSelf = true
                docLast = prot
            }
            // Vidente
            if (alive[seer]) {
                val t = aliveList().filter { it != seer }
                val pickT = t.filter { it !in checked }.ifEmpty { t }
                if (pickT.isNotEmpty()) { val x = pickT[rng.nextInt(pickT.size)]; checked += x; if (isWolf(x)) found += x }
            }
            // Bruja: ve a la víctima; poción de vida y de muerte (una de cada una por partida)
            val witch = holder(R.BRUJA)
            var healed = false; var poisoned = -1
            if (witch >= 0 && alive[witch] && !isWolf(witch)) {
                if (heal && victim >= 0 && victim != prot &&
                    (victim == witch || (seerOut && victim == seer) || rng.nextDouble() < 0.45 + 0.3 * town)) { heal = false; healed = true }
                if (poison && night >= 2) {
                    val known = found.firstOrNull { alive[it] && it != witch }
                    val others = aliveList().filter { it != witch }
                    poisoned = when {
                        known != null && seerOut && rng.nextDouble() < 0.8 -> known
                        others.isNotEmpty() && rng.nextDouble() < 0.12 + 0.15 * town -> pick(others, ::weight)
                        else -> -1
                    }
                    if (poisoned >= 0) poison = false
                }
            }
            if (victim >= 0 && victim != prot && !healed) {
                if (infect) { alphaUsed = true; wolves += victim; found -= victim }
                else kill(victim)
            } else if (infect && (victim == prot || healed)) alphaUsed = true
            if (poisoned >= 0) kill(poisoned)
            if (winner() != null) break

            // ---- Día ----
            if (c.alcalde && mayor < 0 && night == 1) {
                val a = aliveList(); mayor = pick(a) { 1.0 / weight(it) }   // el pueblo elige a quien más confía
            }
            val a = aliveList()
            val knownWolf = found.firstOrNull { alive[it] && isWolf(it) }
            var target: Int? = null
            if (alive[seer] && !isWolf(seer) && knownWolf != null && (seerOut || rng.nextDouble() < 0.3 + 0.6 * town)) {
                seerOut = true
                if (rng.nextDouble() < 0.95 - 0.4 * wolf) target = knownWolf
            }
            if (target == null) target = if (rng.nextDouble() < 0.05) null else pick(a, ::weight)
            // Alcalde: su voto vale doble; a veces es lo que inclina la votación
            if (mayor >= 0 && alive[mayor] && rng.nextDouble() < 0.35) {
                val own = when {
                    isWolf(mayor) -> a.filter { !isWolf(it) }.let { pick(it, ::weight) }
                    mayor == seer && knownWolf != null -> knownWolf
                    else -> pick(a.filter { it != mayor }, ::weight)
                }
                target = own
            }
            if (target != null) kill(target)
        }
        return winner() ?: 1
    }

    private fun rate(n: Int, c: Cfg, town: Double, wolf: Double, seed: Long, g: Int = games): DoubleArray {
        val rng = Random(seed)
        val w = IntArray(3)
        repeat(g) { w[play(n, c, town, wolf, rng)]++ }
        return doubleArrayOf(100.0 * w[0] / g, 100.0 * w[1] / g, 100.0 * w[2] / g)
    }

    private fun base(n: Int) = Rules.recommended(n).let { Cfg(it.lobos, it.doctor, it.cazador) }

    @Test fun simular() {
        assumeTrue("Solo con LOBO_SIM=1", System.getenv("LOBO_SIM") != null)
        val out = StringBuilder()
        out.appendLine("Roles nuevos · modelo Clásico · $games partidas · % de victorias del PUEBLO (habilidad media)")
        out.appendLine("Margen: ±${"%.1f".format(100 * 1.96 * Math.sqrt(0.25 / games))} puntos. 'Δ' = cambio contra el reparto recomendado.\n")

        out.appendLine("===== 1. CADA ROL SOLO, SOBRE EL REPARTO RECOMENDADO =====")
        out.appendLine("n  | recomendado        | base | +Bruja | Bruja×Doc | +Cupido (enam.) | +Alcalde | Lobo Alfa")
        for (n in 6..14) {
            val b = base(n); val s = n * 31L
            val r0 = rate(n, b, 0.5, 0.5, s)[0]
            fun d(c: Cfg): String = if (!c.valid(n)) "  —  " else "%+4.0f".format(rate(n, c, 0.5, 0.5, s)[0] - r0)
            val cup = b.copy(cupido = true)
            val cupR = if (cup.valid(n)) rate(n, cup, 0.5, 0.5, s) else null
            val cupS = if (cupR == null) "      —       " else "%+4.0f (%2.0f%%)   ".format(cupR[0] - r0, cupR[2])
            val bxd = if (b.doc) d(b.copy(doc = false, bruja = true)) else "  —  "
            out.appendLine("%-2d | %-18s | %3.0f%% | %s  | %s     | %s | %s   | %s".format(
                n, b.label().replace(" +Vid", ""), r0, d(b.copy(bruja = true)), bxd, cupS, d(b.copy(alcalde = true)), d(b.copy(alfa = true))))
        }

        out.appendLine("\n===== 2. HABILIDAD: ¿el rol premia jugar bien? (n=10, pueblo hábil − lobos hábiles) =====")
        val b10 = base(10)
        for ((name, c) in listOf("base" to b10, "+Bruja" to b10.copy(bruja = true), "+Cupido" to b10.copy(cupido = true),
                "+Alcalde" to b10.copy(alcalde = true), "Lobo Alfa" to b10.copy(alfa = true))) {
            val hi = rate(10, c, 0.8, 0.2, 77)[0]; val lo = rate(10, c, 0.2, 0.8, 78)[0]
            out.appendLine("%-10s pueblo hábil %3.0f%% · lobos hábiles %3.0f%% · diferencia %2.0f puntos".format(name, hi, lo, hi - lo))
        }

        out.appendLine("\n===== 3. REPARTOS SUGERIDOS POR ROL (el más cerca de 50/50 con ese rol, con ±1 lobo del recomendado) =====")
        val plans = listOf<Pair<String, (Cfg) -> Cfg>>(
            "Bruja" to { c -> c.copy(bruja = true) },
            "Cupido" to { c -> c.copy(cupido = true) },
            "Alcalde" to { c -> c.copy(alcalde = true) },
            "Lobo Alfa" to { c -> c.copy(alfa = true) },
            "Bruja + Alfa" to { c -> c.copy(bruja = true, alfa = true) },
            "Cupido + Alcalde" to { c -> c.copy(cupido = true, alcalde = true) },
        )
        for ((name, add) in plans) {
            out.appendLine("-- $name --")
            for (n in 6..14) {
                val b = base(n)
                val cands = mutableListOf<Cfg>()
                for (l in (b.lobos - 1)..(b.lobos + 1)) for (doc in listOf(false, true)) for (caz in listOf(false, true)) {
                    val c = add(Cfg(l, doc, caz))
                    if (c.valid(n)) cands.add(c)
                }
                val best = cands.map { it to rate(n, it, 0.5, 0.5, n * 97L, games / 2)[0] }
                    // cerca de 50 y, si empatan, el que menos cambia el recomendado
                    .minByOrNull { (c, r) -> abs(r - 50) + 1.5 * abs(c.lobos - b.lobos) + (if (c.doc != b.doc) 1.0 else 0.0) + (if (c.caz != b.caz) 1.0 else 0.0) }!!
                out.appendLine("n=%-2d %-42s %3.0f%%".format(n, best.first.label(), best.second))
            }
        }
        File("build").mkdirs()
        File("build/roles.txt").writeText(out.toString())
        println(out)
    }
}
