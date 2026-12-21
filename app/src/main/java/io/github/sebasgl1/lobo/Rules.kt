package io.github.sebasgl1.lobo

import java.util.Random

enum class Team(val label: String) { PUEBLO("El pueblo"), LOBOS("Los lobos") }

enum class Role(val label: String, val emoji: String, val team: Team) {
    LOBO("Lobo", "🐺", Team.LOBOS),
    ALDEANO("Aldeano", "👨‍🌾", Team.PUEBLO),
    VIDENTE("Vidente", "🔮", Team.PUEBLO),
    DOCTOR("Doctor", "🩺", Team.PUEBLO),
    CAZADOR("Cazador", "🏹", Team.PUEBLO),
    /** Solo en Modo Historia con narrador: el aldeano fijo que es testigo en las noches que toca. */
    TESTIGO("Testigo", "🕯️", Team.PUEBLO),
    /** Aliado secreto de los lobos: conoce a la manada, ellos no lo conocen y la Vidente lo ve inocente. */
    SABOTEADOR("Saboteador", "🗡️", Team.LOBOS),
    /** Gana solo si el pueblo lo elimina en una votación (la partida sigue sin él). */
    BUFON("Bufón", "🃏", Team.PUEBLO),
}

enum class Cause { LOBOS, VOTO, CAZADOR }

/** Lo que cada jugador hace en su turno de la noche. Todos tocan un nombre, para que nadie se delate. */
enum class Action { ATACAR, PROTEGER, INVESTIGAR, SOSPECHAR }

data class RoleSetup(
    val lobos: Int, val vidente: Boolean, val doctor: Boolean, val cazador: Boolean, val testigo: Boolean = false,
    val saboteador: Boolean = false, val bufon: Boolean = false,
) {
    fun specials() = listOf(vidente, doctor, cazador, testigo, saboteador, bufon).count { it }
}

data class Options(
    val revealOnDeath: Boolean = true,
    val quietFirstNight: Boolean = false,
    val seerExact: Boolean = false,
    val doctorSelfOnce: Boolean = true,
    /** Modo Historia: escena del crimen, incriminación y testigos. */
    val story: Boolean = false,
    /** Cada cuántas noches hay testigo en Modo Historia: 0 = nunca, 1 = cada noche, 2 = noche por medio. */
    val witnessEvery: Int = 1,
    /** Primera noche con testigo. */
    val witnessFrom: Int = 1,
    /** Cuántas personas aparecen en la escena del crimen (3 o 4). */
    val sceneSize: Int = 3,
    /** Testigo difícil: la mitad de las veces, el inocente que vio también aparece en la escena (así cruzar pistas no delata al lobo). */
    val witnessInScene: Boolean = false,
    /** Los lobos pueden comprar al próximo testigo, una vez por partida. */
    val corruption: Boolean = false,
    /** Modo narrador: el celular queda en la mesa y la voz llama a cada rol con los ojos cerrados. */
    val narrator: Boolean = false,
    /** Eventos de la noche: desde la 2ª noche, a veces pasa algo especial (niebla, luna de sangre…). */
    val events: Boolean = false,
)

/**
 * Eventos de la noche (opcionales). Se anuncian a todos al caer la noche. [helps] dice a quién favorece,
 * para mantener el balance: unos ayudan a los lobos y otros al pueblo.
 */
enum class Omen(val emoji: String, val title: String, val text: String, val helps: Team) {
    NIEBLA("🌫️", "Niebla espesa", "La niebla no deja ver nada: esta noche la Vidente no descubre a nadie.", Team.LOBOS),
    SANGRE("🩸", "Luna de sangre", "Esta noche el Doctor no puede proteger a nadie.", Team.LOBOS),
    TORMENTA("⛈️", "Tormenta", "Se acerca una tormenta: mañana el pueblo no podrá votar.", Team.LOBOS),
    LUNA_NUEVA("🌑", "Luna nueva", "Sin luz de luna, los lobos no salen a cazar esta noche.", Team.PUEBLO),
    AULLIDO("🐺", "Aullidos en el bosque", "Al amanecer, el pueblo sabrá cuántos lobos siguen vivos.", Team.PUEBLO),
    LUNA_CLARA("🌕", "Luna clara", "La luna brilla tanto que esta noche la Vidente verá el rol exacto de quien mire.", Team.PUEBLO),
    PALOMA("🕊️", "Paloma blanca", "Al amanecer, una paloma blanca se posará sobre alguien inocente.", Team.PUEBLO),
}

/** Todo lo que pasa en la partida, en orden. De aquí salen la línea de tiempo y el guardado. */
sealed class Event {
    data class Night(val n: Int) : Event()
    data class Propose(val wolf: Int, val target: Int) : Event()
    data class WolfChoice(val target: Int, val byChance: Boolean) : Event()
    data class Protect(val doctor: Int, val target: Int) : Event()
    data class Seen(val seer: Int, val target: Int, val isWolf: Boolean) : Event()
    data class Suspect(val player: Int, val target: Int) : Event()
    data class Saved(val target: Int) : Event()
    data class Died(val player: Int, val cause: Cause) : Event()
    data class Day(val n: Int) : Event()
    data object NobodyVoted : Event()
    data class Win(val team: Team) : Event()
    // Modo Historia
    data class FrameVote(val wolf: Int, val target: Int) : Event()
    data class Scene(val victim: Int, val saved: Boolean, val suspects: List<Int>) : Event()
    data class Witness(val witness: Int, val a: Int, val b: Int, val corrupted: Boolean) : Event()
    data object CorruptionUsed : Event()
    data class VoteCast(val voter: Int, val target: Int) : Event()
    // Eventos de la noche
    data class OmenNight(val night: Int, val omen: Omen) : Event()
    data class Dove(val player: Int) : Event()
}

/** A quién llama el narrador, en orden, durante la noche. */
enum class Call { INTRO, LOBOS, DOCTOR, VIDENTE, TESTIGO, AMANECER }

/** Un llamado del narrador. actor = -1: ese rol ya murió y el turno se simula para no delatarlo. */
data class NarratorStep(val call: Call, val actor: Int)

/** Lo que ve la Vidente. [exact]: con Luna clara ve el rol exacto (el Saboteador sigue viéndose como Aldeano). */
data class SeerResult(val target: Int, val isWolf: Boolean, val role: Role, val exact: Boolean = false)

data class DawnResult(val deaths: List<Int>, val saved: Boolean, val scene: List<Int> = emptyList())

/** Reglas puras, sin nada de Android, para poder probarlas en cada compilación. */
object Rules {
    const val MIN_PLAYERS = 5
    /** Probabilidad de que una noche (desde la 2ª) tenga evento, si están activados. */
    const val OMEN_CHANCE = 0.35

    /**
     * Reparto recomendado del Modo Clásico, escogido con el simulador de balance (BalanceSim, 10.000 partidas
     * por reparto) como el más cercano a que pueblo y lobos ganen la mitad de las veces con habilidad media.
     * Siempre hay Vidente. Con 6 jugadores ningún reparto llega a 50/50 (el mejor da 38%).
     */
    fun recommended(n: Int): RoleSetup = when {
        n <= 5 -> RoleSetup(1, vidente = true, doctor = true, cazador = false)
        n <= 8 -> RoleSetup(2, vidente = true, doctor = true, cazador = true)
        n == 9 -> RoleSetup(2, vidente = true, doctor = true, cazador = false)
        n == 10 -> RoleSetup(2, vidente = true, doctor = false, cazador = true)
        n == 11 -> RoleSetup(2, vidente = true, doctor = true, cazador = false)
        n <= 15 -> RoleSetup(3, vidente = true, doctor = true, cazador = true)
        n == 16 -> RoleSetup(3, vidente = true, doctor = false, cazador = false)
        else -> RoleSetup(4, vidente = true, doctor = true, cazador = true)
    }

    /**
     * Reparto recomendado del Modo Historia (mismo simulador). La escena del crimen y el testigo ayudan al
     * pueblo, así que el Saboteador aparece desde 7 jugadores y el 4º lobo desde 15.
     */
    fun recommendedStory(n: Int): RoleSetup = when {
        n <= 5 -> RoleSetup(1, vidente = true, doctor = false, cazador = false)
        n == 6 -> RoleSetup(2, vidente = true, doctor = true, cazador = false)
        n <= 8 -> RoleSetup(2, vidente = true, doctor = true, cazador = true, saboteador = true)
        n == 9 -> RoleSetup(2, vidente = true, doctor = true, cazador = false, saboteador = true)
        n == 10 -> RoleSetup(3, vidente = true, doctor = true, cazador = false)
        n == 11 -> RoleSetup(3, vidente = true, doctor = true, cazador = true, saboteador = true)
        n == 12 -> RoleSetup(3, vidente = true, doctor = false, cazador = true)
        n == 13 -> RoleSetup(3, vidente = true, doctor = true, cazador = false, saboteador = true)
        n == 14 -> RoleSetup(3, vidente = true, doctor = false, cazador = true, saboteador = true)
        n == 15 -> RoleSetup(4, vidente = true, doctor = true, cazador = true, saboteador = true)
        n == 16 -> RoleSetup(4, vidente = true, doctor = true, cazador = false, saboteador = true)
        else -> RoleSetup(4, vidente = true, doctor = true, cazador = true, saboteador = true)
    }

    /** Sospechosos en la escena del crimen: 3 en grupos pequeños, 4 desde 7 jugadores. */
    fun sceneSize(n: Int) = if (n >= 7) 4 else 3

    fun setupError(n: Int, s: RoleSetup): String? = when {
        n < MIN_PLAYERS -> "Se necesitan mínimo $MIN_PLAYERS jugadores"
        s.lobos < 1 -> "Debe haber al menos un lobo"
        s.lobos >= n - s.lobos -> "Hay demasiados lobos para $n jugadores"
        s.lobos + s.specials() > n -> "No alcanzan los jugadores para tantos roles"
        else -> null
    }

    /** Peso para volver a ser lobo según el historial reciente (L = fue lobo, P = pueblo). */
    fun wolfWeight(h: String): Double {
        val streak = h.reversed().takeWhile { it == 'L' }.length
        val recent = h.takeLast(3).count { it == 'L' }
        return if (streak >= 2) 0.05 else 1.0 / (1.0 + 1.5 * recent)
    }

    /** Reparto justo: al azar, pero quien fue lobo hace poco tiene menos probabilidad de repetir. */
    fun assignRoles(names: List<String>, s: RoleSetup, hist: Map<String, String>, rng: Random): List<Role> {
        val pool = names.indices.toMutableList()
        val wolves = mutableSetOf<Int>()
        repeat(s.lobos) {
            val w = pool.map { wolfWeight(hist[names[it]] ?: "") }
            var r = rng.nextDouble() * w.sum()
            var pick = pool.last()
            for ((j, i) in pool.withIndex()) {
                r -= w[j]
                if (r <= 0) { pick = i; break }
            }
            wolves.add(pick)
            pool.remove(pick)
        }
        val specials = mutableListOf<Role>()
        if (s.vidente) specials.add(Role.VIDENTE)
        if (s.doctor) specials.add(Role.DOCTOR)
        if (s.cazador) specials.add(Role.CAZADOR)
        if (s.testigo) specials.add(Role.TESTIGO)
        if (s.saboteador) specials.add(Role.SABOTEADOR)
        if (s.bufon) specials.add(Role.BUFON)
        pool.shuffle(rng)
        val roles = Array(names.size) { Role.ALDEANO }
        wolves.forEach { roles[it] = Role.LOBO }
        specials.forEachIndexed { k, r -> roles[pool[k]] = r }
        return roles.toList()
    }

    fun pushHistory(hist: Map<String, String>, names: List<String>, roles: List<Role>): Map<String, String> {
        val out = hist.toMutableMap()
        names.forEachIndexed { i, n -> out[n] = ((out[n] ?: "") + if (roles[i] == Role.LOBO) 'L' else 'P').takeLast(6) }
        return out
    }
}

/**
 * Una partida. Se juega pasando el celular: cada noche todos los vivos reciben un turno
 * y tocan un nombre; la app resuelve todo al amanecer.
 */
class Match(
    val names: List<String>,
    val roles: List<Role>,
    val options: Options,
    private val rng: Random,
) {
    val alive = BooleanArray(names.size) { true }
    var night = 0
        private set
    val log = mutableListOf<Event>()

    var doctorLast = -1
        private set
    var doctorSelfUsed = false
        private set
    /** Cazador muerto que todavía debe disparar. */
    var pendingHunter = -1
        private set
    var winner: Team? = null
        private set

    // Modo Historia
    var witness = -1
        private set
    var witnessPair: Pair<Int, Int>? = null
        private set
    var corruptNext = false
        private set
    var corruptionUsed = false
        private set
    /** Testigo difícil: el inocente que vio el testigo y que también saldrá en la escena (-1 = nadie). */
    var sceneGuest = -1
        private set

    // Acciones de la noche en curso
    private val frames = LinkedHashMap<Int, Int>()
    private val proposals = LinkedHashMap<Int, Int>()
    private var protectTarget = -1
    private val acted = mutableSetOf<Int>()

    val size get() = names.size
    fun isWolf(p: Int) = roles[p] == Role.LOBO
    fun aliveList() = names.indices.filter { alive[it] }
    fun wolvesAlive() = names.indices.count { alive[it] && isWolf(it) }
    fun othersAlive() = names.indices.count { alive[it] && !isWolf(it) }
    fun wolfMates(p: Int) = names.indices.filter { it != p && isWolf(it) }

    /** Empieza una noche nueva. */
    fun startNight() {
        night++
        proposals.clear()
        frames.clear()
        protectTarget = -1
        acted.clear()
        log.add(Event.Night(night))
        chooseOmen()
        chooseWitness()
    }

    /** Evento de la noche en curso (se mantiene durante el día siguiente), o null. */
    val omen: Omen? get() {
        for (i in log.indices.reversed()) {
            val e = log[i]
            if (e is Event.OmenNight) return if (e.night == night) e.omen else null
            if (e is Event.Night) return null   // el evento se anota justo después de Night
        }
        return null
    }

    /** Paloma blanca: el inocente señalado esta mañana, o -1. */
    val dove: Int get() {
        for (i in log.indices.reversed()) {
            val e = log[i]
            if (e is Event.Dove) return e.player
            if (e is Event.Night) return -1
        }
        return -1
    }

    /** Tormenta: hoy el pueblo no vota. */
    val stormDay get() = omen == Omen.TORMENTA

    /** El rol está en la partida y su efecto se nota (vivo, o muerto pero en secreto). */
    private fun roleActive(r: Role) = holder(r).let { it >= 0 && (alive[it] || !options.revealOnDeath) }

    private fun omenApplies(o: Omen) = when (o) {
        Omen.NIEBLA, Omen.LUNA_CLARA -> roleActive(Role.VIDENTE)
        Omen.SANGRE -> roleActive(Role.DOCTOR)
        else -> true
    }

    private fun chooseOmen() {
        if (!options.events || night < 2) return
        if (rng.nextDouble() >= Rules.OMEN_CHANCE) return
        val last = log.lastOrNull { it is Event.OmenNight }?.let { (it as Event.OmenNight).omen }
        val ok = Omen.entries.filter { it != last && omenApplies(it) }
        if (ok.isEmpty()) return
        log.add(Event.OmenNight(night, ok[rng.nextInt(ok.size)]))
    }

    /** ¿Esta noche hay testigo? (según la frecuencia escogida). */
    val isWitnessNight get() = options.story && options.witnessEvery > 0 && night >= options.witnessFrom &&
        (night - options.witnessFrom) % options.witnessEvery == 0

    /** ¿El Bufón logró que el pueblo lo eliminara? */
    val bufonWon get() = log.any { it is Event.Died && it.cause == Cause.VOTO && roles[it.player] == Role.BUFON }

    /** Quién ganó, jugador por jugador (el Bufón gana aparte; el Saboteador gana con los lobos). */
    fun isWinner(p: Int): Boolean = when {
        roles[p] == Role.BUFON -> bufonWon
        else -> winner != null && roles[p].team == winner
    }

    /**
     * Modo Historia: un aldeano vivo ve a dos personas; una es lobo (salvo que los lobos lo hayan comprado).
     * Pasando el celular es un aldeano al azar cada noche; con narrador es siempre el Testigo.
     */
    private fun chooseWitness() {
        witness = -1
        witnessPair = null
        sceneGuest = -1
        if (!isWitnessNight) return
        val villagers = if (options.narrator) aliveList().filter { roles[it] == Role.TESTIGO }
            else aliveList().filter { roles[it] == Role.ALDEANO }
        if (villagers.isEmpty()) return
        val w = villagers[rng.nextInt(villagers.size)]
        val innocents = aliveList().filter { !isWolf(it) && it != w }
        val wolves = aliveList().filter { isWolf(it) }
        val corrupted = corruptNext && innocents.size >= 2
        val pair: List<Int> = if (corrupted) {
            innocents.shuffled(rng).take(2)
        } else {
            if (wolves.isEmpty() || innocents.isEmpty()) return
            listOf(wolves[rng.nextInt(wolves.size)], innocents[rng.nextInt(innocents.size)]).shuffled(rng)
        }
        if (corrupted) corruptNext = false
        witness = w
        witnessPair = pair[0] to pair[1]
        if (options.witnessInScene && !corrupted && rng.nextBoolean()) sceneGuest = pair.first { !isWolf(it) }
        log.add(Event.Witness(w, pair[0], pair[1], corrupted))
    }

    /** Lo que vio el testigo, solo para él. */
    fun witnessFor(p: Int): Pair<Int, Int>? = if (p == witness) witnessPair else null

    /** Modo Historia: los lobos escogen a un inocente para dejar pistas falsas en la escena. */
    fun frameTargets(p: Int): List<Int> = if (options.story && isWolf(p)) aliveList().filter { !isWolf(it) } else emptyList()

    fun frame(p: Int, target: Int) {
        require(options.story && isWolf(p) && alive[p]) { "Solo los lobos incriminan en Modo Historia" }
        require(target in frameTargets(p)) { "Objetivo no permitido" }
        frames[p] = target
        log.add(Event.FrameVote(p, target))
    }

    /**
     * ¿Todavía puede haber un testigo? Si los roles muertos quedan en secreto se responde que sí aunque
     * ya no quede ninguno vivo, para no contárselo a los lobos.
     */
    private fun witnessPossible(): Boolean {
        if (!options.story || options.witnessEvery <= 0) return false
        val r = if (options.narrator) Role.TESTIGO else Role.ALDEANO
        return names.indices.any { roles[it] == r && (alive[it] || !options.revealOnDeath) }
    }

    val canCorrupt get() = options.corruption && !corruptionUsed && witnessPossible()

    /** Los lobos compran al próximo testigo (una vez por partida). */
    fun requestCorruption(p: Int) {
        require(isWolf(p) && canCorrupt) { "No se puede comprar al testigo" }
        corruptionUsed = true
        corruptNext = true
        log.add(Event.CorruptionUsed)
    }

    val isQuietNight get() = (options.quietFirstNight && night == 1) || omen == Omen.LUNA_NUEVA

    /** Orden de turnos: los vivos en círculo, empezando cada noche por alguien distinto. */
    fun nightOrder(): List<Int> {
        val a = aliveList()
        if (a.isEmpty()) return a
        val start = (night - 1).mod(a.size)
        return a.drop(start) + a.take(start)
    }

    fun actionFor(p: Int): Action = when {
        roles[p] == Role.VIDENTE && omen != Omen.NIEBLA -> Action.INVESTIGAR
        isQuietNight -> Action.SOSPECHAR
        roles[p] == Role.LOBO -> Action.ATACAR
        roles[p] == Role.DOCTOR && omen != Omen.SANGRE -> Action.PROTEGER
        else -> Action.SOSPECHAR
    }

    /**
     * Guion de la noche con narrador. Si el rol queda en secreto al morir, se llama a todos los roles
     * aunque estén muertos (con turno simulado), para que nadie sepa quién murió por los llamados.
     * Si se revela el rol al morir, ya todos saben quién murió: los roles muertos no se llaman.
     */
    fun narratorSteps(): List<NarratorStep> {
        fun actorOf(r: Role): Int = holder(r).let { if (it >= 0 && alive[it]) it else -1 }
        /** El rol está en la partida y hay que llamarlo (vivo, o muerto pero en secreto). */
        fun call(r: Role): Boolean = holder(r).let { it >= 0 && (alive[it] || !options.revealOnDeath) }
        val out = mutableListOf(NarratorStep(Call.INTRO, -1))
        out.add(NarratorStep(Call.LOBOS, packActor()))
        // Con niebla o luna de sangre (anunciadas a todos) esos roles no se llaman
        if (call(Role.DOCTOR) && !isQuietNight && omen != Omen.SANGRE) out.add(NarratorStep(Call.DOCTOR, actorOf(Role.DOCTOR)))
        if (call(Role.VIDENTE) && omen != Omen.NIEBLA) out.add(NarratorStep(Call.VIDENTE, actorOf(Role.VIDENTE)))
        if (call(Role.TESTIGO) && isWitnessNight) out.add(NarratorStep(Call.TESTIGO, if (witness >= 0) witness else -1))
        out.add(NarratorStep(Call.AMANECER, -1))
        return out
    }

    /** Quién tiene un rol (vivo o muerto); -1 si no está en la partida. */
    fun holder(r: Role): Int = roles.indexOf(r)

    /** Con narrador, los lobos escogen juntos y uno toca el celular: se anota a nombre del primer lobo vivo. */
    fun packActor(): Int = names.indices.firstOrNull { alive[it] && isWolf(it) } ?: -1

    fun doctorCanSelf(): Boolean = !options.doctorSelfOnce || !doctorSelfUsed

    fun targetsFor(p: Int): List<Int> = aliveList().filter { t ->
        when (actionFor(p)) {
            Action.ATACAR -> !isWolf(t)
            Action.PROTEGER -> t != doctorLast && (t != p || doctorCanSelf())
            Action.INVESTIGAR, Action.SOSPECHAR -> t != p
        }
    }

    /** Propuestas de los lobos que ya jugaron su turno esta noche (las ve el siguiente lobo). */
    fun proposalsSoFar(): Map<Int, Int> = proposals.toMap()

    fun hasActed(p: Int) = p in acted

    /** Lo que pasó esta noche, desde que cayó. */
    private fun tonight(): List<Event> = log.subList(log.indexOfLast { it is Event.Night }.coerceAtLeast(0), log.size)

    /** A quién escogió [p] esta noche, o -1 si todavía no ha jugado (sirve al volver a una partida guardada). */
    fun chosenTonight(p: Int): Int {
        for (e in tonight()) when (e) {
            is Event.Propose -> if (e.wolf == p) return e.target
            is Event.Protect -> if (e.doctor == p) return e.target
            is Event.Seen -> if (e.seer == p) return e.target
            is Event.Suspect -> if (e.player == p) return e.target
            else -> {}
        }
        return -1
    }

    /** Lo que ya descubrió la Vidente esta noche: al volver a la partida ve lo mismo, sin poder mirar a otra persona. */
    fun seenTonight(p: Int): SeerResult? =
        tonight().firstNotNullOfOrNull { (it as? Event.Seen)?.takeIf { e -> e.seer == p } }?.let { seerResult(it.target) }

    /** El Saboteador engaña a la Vidente: sale como un aldeano cualquiera. */
    private fun seerResult(target: Int) = SeerResult(
        target, isWolf(target), if (roles[target] == Role.SABOTEADOR) Role.ALDEANO else roles[target], exact = omen == Omen.LUNA_CLARA,
    )

    /** Registra la acción de un jugador. Para la Vidente devuelve lo que descubrió. */
    fun act(p: Int, target: Int): SeerResult? {
        require(alive[p]) { "Un jugador muerto no puede actuar" }
        require(p !in acted) { "Ya jugó esta noche" }
        require(target in targetsFor(p)) { "Objetivo no permitido" }
        acted.add(p)
        return when (actionFor(p)) {
            Action.ATACAR -> { proposals[p] = target; log.add(Event.Propose(p, target)); null }
            Action.PROTEGER -> {
                protectTarget = target
                if (target == p) doctorSelfUsed = true
                log.add(Event.Protect(p, target))
                null
            }
            Action.INVESTIGAR -> {
                val r = seerResult(target)
                log.add(Event.Seen(p, target, r.isWolf))
                r
            }
            Action.SOSPECHAR -> { log.add(Event.Suspect(p, target)); null }
        }
    }

    /** Víctima de los lobos: la más propuesta; si empatan, al azar entre las empatadas. */
    private fun wolfTarget(): Int {
        if (proposals.isEmpty()) return -1
        val counts = proposals.values.groupingBy { it }.eachCount()
        val max = counts.values.max()
        val top = counts.filter { it.value == max }.keys.toList()
        val pick = if (top.size == 1) top[0] else top[rng.nextInt(top.size)]
        log.add(Event.WolfChoice(pick, top.size > 1))
        return pick
    }

    /** Resuelve la noche: todo pasa al mismo tiempo. */
    fun resolveDawn(): DawnResult {
        val target = wolfTarget()
        doctorLast = protectTarget
        val deaths = mutableListOf<Int>()
        var saved = false
        if (target >= 0) {
            if (target == protectTarget) {
                saved = true
                log.add(Event.Saved(target))
            } else {
                kill(target, Cause.LOBOS)
                deaths.add(target)
            }
        }
        val scene = if (options.story) buildScene(target, saved, deaths) else emptyList()
        log.add(Event.Day(night))
        if (omen == Omen.PALOMA) {
            val pure = aliveList().filter { roles[it].team == Team.PUEBLO && roles[it] != Role.BUFON }
            if (pure.isNotEmpty()) log.add(Event.Dove(pure[rng.nextInt(pure.size)]))
        }
        checkWinner()
        return DawnResult(deaths, saved, scene)
    }

    /**
     * Escena del crimen: un lobo vivo, el inocente incriminado y el resto al azar hasta completar
     * [Options.sceneSize]. Con testigo difícil, a veces uno de esos lugares es el inocente que vio el testigo.
     */
    private fun buildScene(target: Int, saved: Boolean, deaths: List<Int>): List<Int> {
        val wolves = aliveList().filter { isWolf(it) }
        if (wolves.isEmpty()) return emptyList()
        val wolf = wolves[rng.nextInt(wolves.size)]
        val frameOptions = frames.values.filter { alive[it] && !isWolf(it) && it !in deaths }
        val framed = if (frameOptions.isNotEmpty()) {
            val counts = frameOptions.groupingBy { it }.eachCount()
            val max = counts.values.max()
            val top = counts.filter { it.value == max }.keys.toList()
            top[rng.nextInt(top.size)]
        } else {
            val inn = aliveList().filter { !isWolf(it) }
            if (inn.isEmpty()) -1 else inn[rng.nextInt(inn.size)]
        }
        val chosen = mutableListOf(wolf)
        if (framed >= 0) chosen.add(framed)
        val size = options.sceneSize.coerceIn(2, 6)
        if (sceneGuest >= 0 && alive[sceneGuest] && sceneGuest !in chosen && chosen.size < size) chosen.add(sceneGuest)
        val rest = aliveList().filter { it !in chosen }.shuffled(rng)
        chosen.addAll(rest.take((size - chosen.size).coerceAtLeast(0)))
        val suspects = chosen.shuffled(rng)
        log.add(Event.Scene(target, saved, suspects))
        return suspects
    }

    /** Eliminación por votación del pueblo; null = no eliminar a nadie. */
    fun vote(target: Int?) {
        if (target == null) {
            log.add(Event.NobodyVoted)
            return
        }
        require(alive[target]) { "Ya estaba muerto" }
        kill(target, Cause.VOTO)
        checkWinner()
    }

    fun hunterTargets(): List<Int> = aliveList()

    /** El Cazador muerto se lleva a alguien con él. */
    fun hunterShoot(target: Int) {
        require(pendingHunter >= 0) { "No hay cazador pendiente" }
        require(alive[target]) { "Ya estaba muerto" }
        pendingHunter = -1
        kill(target, Cause.CAZADOR)
        checkWinner()
    }

    private fun kill(p: Int, cause: Cause) {
        alive[p] = false
        log.add(Event.Died(p, cause))
        if (roles[p] == Role.CAZADOR) pendingHunter = p
    }

    /** Si hay un cazador por disparar, el ganador se decide después del disparo. */
    private fun checkWinner() {
        if (winner != null || pendingHunter >= 0) return
        val w = when {
            wolvesAlive() == 0 -> Team.PUEBLO
            wolvesAlive() >= othersAlive() -> Team.LOBOS
            else -> null
        }
        if (w != null) {
            winner = w
            log.add(Event.Win(w))
        }
    }

    /** Avance de la noche en curso (para guardarla si Android cierra la app a mitad de la ronda). */
    fun nightProposals(): Map<Int, Int> = proposals.toMap()
    fun nightFrames(): Map<Int, Int> = frames.toMap()
    fun nightProtect(): Int = protectTarget
    fun nightActed(): Set<Int> = acted.toSet()

    /** Restaura el avance de la noche: quien ya jugó no vuelve a jugar ni puede cambiar su elección. */
    fun restoreNight(props: Map<Int, Int>, protect: Int, done: Set<Int>, frameProps: Map<Int, Int> = emptyMap()) {
        proposals.clear(); proposals.putAll(props)
        frames.clear(); frames.putAll(frameProps)
        protectTarget = protect
        acted.clear(); acted.addAll(done)
    }

    /** Restaura una partida guardada reproduciendo sus datos básicos. */
    /** Datos del Modo Historia al restaurar una partida guardada. */
    fun restoreStory(w: Int, pair: Pair<Int, Int>?, corruptN: Boolean, corruptUsed: Boolean, guest: Int = -1) {
        witness = w; witnessPair = pair; corruptNext = corruptN; corruptionUsed = corruptUsed; sceneGuest = guest
    }

    /** Registra quién votó por quién en el día (opcional). */
    fun recordVote(voter: Int, target: Int) { log.add(Event.VoteCast(voter, target)) }

    fun restore(aliveNow: List<Boolean>, nightNow: Int, docLast: Int, docSelf: Boolean, hunter: Int, win: Team?, events: List<Event>) {
        aliveNow.forEachIndexed { i, v -> alive[i] = v }
        night = nightNow
        doctorLast = docLast
        doctorSelfUsed = docSelf
        pendingHunter = hunter
        winner = win
        log.clear()
        log.addAll(events)
    }
}

/** Un motivo de puntos en el marcador ("Ganó el pueblo", +2). */
data class ScorePart(val label: String, val points: Int)

/** Puntos de un jugador en una partida, con el detalle. */
data class ScoreLine(val player: Int, val parts: List<ScorePart>) {
    val total get() = parts.sumOf { it.points }
}

/**
 * Marcador opcional por partida (para jugar varias partidas en una sesión y ver quién suma más).
 * Ganar vale más a quien es minoría: los lobos son menos, así que ganan más por victoria.
 */
object Scoring {
    const val WIN_PUEBLO = 2
    const val WIN_LOBOS = 4
    const val BUFON = 5
    const val SURVIVE = 1
    const val SEER_WOLF = 1
    const val DOCTOR_SAVE = 1
    const val HUNTER_WOLF = 2
    const val WITNESS_WOLF = 1
    const val VOTE_WOLF = 1
    const val FOOLED = 1

    fun score(m: Match): List<ScoreLine> {
        val parts = m.names.indices.map { mutableListOf<ScorePart>() }
        fun add(p: Int, label: String, pts: Int) { if (p in parts.indices) parts[p].add(ScorePart(label, pts)) }
        fun evil(p: Int) = m.roles[p].team == Team.LOBOS
        /** Del pueblo de verdad (el Bufón juega para él mismo). */
        fun good(p: Int) = m.roles[p].team == Team.PUEBLO && m.roles[p] != Role.BUFON
        val winner = m.winner

        // Por ganar
        m.names.indices.forEach { p ->
            when {
                m.roles[p] == Role.BUFON -> if (m.bufonWon) add(p, "🃏 Logró que lo eliminaran", BUFON)
                winner == Team.LOBOS && evil(p) -> add(p, "🐺 Ganaron los lobos", WIN_LOBOS)
                winner == Team.PUEBLO && good(p) -> add(p, "👨‍🌾 Ganó el pueblo", WIN_PUEBLO)
            }
            if (winner != null && m.alive[p] && m.roles[p] != Role.BUFON && m.roles[p].team == winner) add(p, "❤️ Sobrevivió", SURVIVE)
        }

        // Por jugadas
        var lastVoted = -1
        val votedOut = mutableSetOf<Int>()
        val witnessSaw = mutableListOf<Pair<Int, Int>>()   // testigo → lobo que vio
        val wolves = m.names.indices.filter { evil(it) }
        val found = mutableSetOf<Int>()   // cada lobo descubierto cuenta una sola vez
        for (e in m.log) when (e) {
            is Event.Seen -> if (e.isWolf && found.add(e.target)) add(e.seer, "🔮 Descubrió a un lobo", SEER_WOLF)
            is Event.Saved -> add(m.holder(Role.DOCTOR), "🩺 Salvó a alguien", DOCTOR_SAVE)
            is Event.Witness -> if (!e.corrupted) listOf(e.a, e.b).firstOrNull { m.isWolf(it) }?.let { witnessSaw.add(e.witness to it) }
            is Event.Died -> {
                lastVoted = if (e.cause == Cause.VOTO) e.player else -1
                when (e.cause) {
                    Cause.CAZADOR -> if (evil(e.player)) add(m.holder(Role.CAZADOR), "🏹 Su flecha mató a un lobo", HUNTER_WOLF)
                    Cause.VOTO -> {
                        votedOut.add(e.player)
                        if (good(e.player)) wolves.forEach { add(it, "🎭 El pueblo eliminó a un inocente", FOOLED) }
                    }
                    Cause.LOBOS -> {}
                }
            }
            is Event.VoteCast -> if (e.target == lastVoted && evil(e.target) && good(e.voter)) add(e.voter, "🗳️ Votó por un lobo", VOTE_WOLF)
            is Event.Night, is Event.Day -> lastVoted = -1
            else -> {}
        }
        witnessSaw.distinct().forEach { (w, wolf) -> if (wolf in votedOut && good(w)) add(w, "🕯️ El lobo que vio cayó", WITNESS_WOLF) }
        return parts.mapIndexed { p, l -> ScoreLine(p, l.groupBy { it.label }.map { (k, v) -> ScorePart(if (v.size > 1) "$k ×${v.size}" else k, v.sumOf { it.points }) }) }
    }
}
