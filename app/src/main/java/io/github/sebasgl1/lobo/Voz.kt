package io.github.sebasgl1.lobo

import java.text.Normalizer

/**
 * Voz grabada del narrador. Cada frase se arma con pedazos de audio (assets/voz/<id>.ogg):
 * frases fijas del guion y nombres sueltos, que se reproducen uno tras otro.
 *
 * [text] es lo que se muestra en pantalla y lo que dice la voz de Android si falta algún pedazo.
 */
data class Voz(val text: String, val segs: List<Seg>) {
    sealed interface Seg {
        /** Frase grabada del guion. */
        data class Clip(val id: String) : Seg
        /** Nombre de un jugador: suena su grabación si existe; si no, lo dice la voz de Android. */
        data class Name(val name: String) : Seg
        /** Frase que puede no estar grabada: suena [id] si existe; si no (o sin id), la dice la voz de Android. */
        data class Line(val id: String?, val text: String) : Seg
    }

    companion object {
        val EMPTY = Voz("", emptyList())
        fun clip(text: String, id: String) = Voz(text, listOf(Seg.Clip(id)))

        /** Cuenta regresiva: 3, 2, 1 grabados; otros números con la voz de Android. */
        fun count(n: Int) = when (n) {
            3 -> clip("Tres…", "tres")
            2 -> clip("Dos…", "dos")
            1 -> clip("Uno…", "uno")
            else -> Voz("$n", emptyList())
        }
    }
}

object VozIds {
    /** Igual que en tools de voces (hacer_guion.py): sin tildes, minúsculas, y "_" en lo que no sea letra o número. */
    fun slug(s: String): String {
        val n = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        return n.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
    }

    fun name(n: String) = "n_" + slug(n)

    fun role(r: Role) = "era_" + r.name.lowercase()

    fun omen(o: Omen) = "evento_" + o.name.lowercase()

    /** Frases del guion que puede pedir la app (para revisar en las pruebas que no haya ids inventados). */
    val PHRASES: Set<String> = buildSet {
        (1..5).forEach { add("intro_$it") }
        addAll(listOf("lobos_abrir_1", "lobos_abrir", "lobos_tranquila_historia", "lobos_tranquila",
            "lobos_historia", "lobos_normal", "lobos_cerrar", "doctor_abrir", "doctor_cerrar", "vidente_abrir",
            "vidente_cerrar", "testigo_abrir", "testigo_cerrar", "amanecer", "y", "nadie_salvado",
            "nadie_tranquila", "rol_secreto", "escena_cerca", "escena_final", "discutir", "cazador", "eliminado",
            "eliminado_bufon", "disparo", "nadie_eliminado", "tres", "dos", "uno", "senalen", "defensa",
            "tiempo", "ganan_lobos", "gana_pueblo", "bufon_gano", "esta_vivo", "prueba"))
        Omen.entries.forEach { add(omen(it)) }
        (1..4).forEach { add("muerte_$it") }
        Role.entries.forEach { add(role(it)) }
        (0..7).forEach { add("escena_muerto_$it"); add("escena_salvado_$it"); add("escena_ruidos_$it") }
        (0..11).forEach { add("act_$it") }
    }
}
